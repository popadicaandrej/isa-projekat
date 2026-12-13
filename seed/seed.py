"""
Punjenje baze OnlyKicks test podacima.

Redosled: brendovi -> korisnici -> patike -> velicine -> fabrike -> komentari.
Sve se radi u jednoj transakciji (TRUNCATE + COPY), pa se skripta moze pokrenuti
ponovo i uvek daje isto stanje, bez duplikata. Ako pukne na pola, baza ostaje kakva je bila.
Indeksi i strani kljucevi se uklone pre punjenja i naprave ponovo posle, jer je to
mnogo brze nego da se azuriraju za svaki red.
"""

import io
import os
import random
import time
import unicodedata
from contextlib import contextmanager
from datetime import datetime, timedelta, timezone

import psycopg
from minio import Minio
from minio.deleteobjects import DeleteObject
from PIL import Image, ImageDraw, ImageFont

from data import (BRANDS, COLORS, COMMENT_SENTENCES, EMAIL_DOMAINS, FACTORY_KINDS, FACTORY_WORDS, FIRST_NAMES,
                  LAST_NAMES, MATERIALS, MODELS, PLACES, REPLY_SENTENCES)

SCALE = float(os.environ.get("SEED_SCALE", "1"))
N_CUSTOMERS = int(1_000_000 * SCALE)
N_ADMINS = int(10_000 * SCALE)
N_SNEAKERS = int(500_000 * SCALE)
N_FACTORIES = int(50_000 * SCALE)
COMMENTS_PER_SNEAKER = 5
BIG_THREAD_COMMENTS = 1200
BATCH = 50_000

# Unapred izracunat BCrypt hes (cost 10), da se ne racuna milion puta
HASH_PASSWORD123 = "$2b$10$IYro/OpBTB.hjRzS1L2H5.9PopAylPCsoUW8fjvasJ975eJmT0qEu"
HASH_ADMIN12345 = "$2b$10$UUqXDe6tW6UG/vX5TP5ZR.e3r5gD8PbAQuXqBHMZIq8biYhNJoWx."

TABLES = ["image_moves", "comments", "sneaker_images", "sneaker_sizes", "sneakers", "factories", "brands", "users", "mail_outbox"]

rng = random.Random(2027)
NOW = datetime.now(timezone.utc).replace(microsecond=0)


@contextmanager
def timed(label):
    start = time.perf_counter()
    print(f"{label} ...", flush=True)
    yield
    print(f"{label}: {time.perf_counter() - start:.1f} s", flush=True)


def ascii_name(text):
    text = text.replace("đ", "dj").replace("Đ", "Dj").replace("ı", "i").replace("ß", "ss")
    text = unicodedata.normalize("NFKD", text).encode("ascii", "ignore").decode().lower()
    return "".join(ch for ch in text if ch.isalpha())


def card_number():
    """16 cifara sa ispravnom kontrolnom cifrom (Luhn), Visa ili Mastercard prefiks."""
    prefix = rng.choice(["4", "4", "4", "51", "52", "53", "54", "55"])
    length = 15 - len(prefix)
    digits = prefix + str(rng.randrange(10 ** length)).zfill(length)
    total = 0
    for i, ch in enumerate(reversed(digits)):
        n = int(ch)
        if i % 2 == 0:
            n *= 2
            if n > 9:
                n -= 9
        total += n
    return digits + str((10 - total % 10) % 10)


def email_for(first, last, user_id, domain):
    """Razliciti obrasci; broj je jedinstven za svaki id (mnozenje po modulu), pa su i emailovi jedinstveni."""
    f, l = ascii_name(first), ascii_name(last)
    n = (user_id * 7919) % 10_000_000
    pattern = rng.randrange(5)
    if pattern == 0:
        local = f"{f}.{l}{n}"
    elif pattern == 1:
        local = f"{f[0]}{l}{n}"
    elif pattern == 2:
        local = f"{f}_{l}{n}"
    elif pattern == 3:
        local = f"{l}.{f}{n}"
    else:
        local = f"{f}{l}{n}"
    return f"{local}@{domain}"


def ts(value):
    return value.strftime("%Y-%m-%d %H:%M:%S+00")


NULL = "\\N"


def line(*fields):
    """Jedan red za COPY u tekstualnom formatu (polja odvojena tabom)."""
    return "\t".join(str(f) for f in fields) + "\n"


def copy_rows(cur, table, columns, rows):
    """rows je generator vec formatiranih TSV linija; salju se u paketima."""
    with cur.copy(f"COPY {table} ({', '.join(columns)}) FROM STDIN") as copy:
        buffer = []
        for line in rows:
            buffer.append(line)
            if len(buffer) >= BATCH:
                copy.write("".join(buffer))
                buffer.clear()
        if buffer:
            copy.write("".join(buffer))


# ---------------------------------------------------------------- indeksi

def drop_indexes_and_foreign_keys(cur):
    cur.execute("""
        SELECT conrelid::regclass::text, conname, pg_get_constraintdef(oid)
        FROM pg_constraint
        WHERE contype = 'f' AND conrelid::regclass::text = ANY(%s)
    """, (TABLES,))
    foreign_keys = cur.fetchall()
    cur.execute("""
        SELECT i.indexname, i.indexdef
        FROM pg_indexes i
        WHERE i.schemaname = 'public' AND i.tablename = ANY(%s)
          AND i.indexname NOT IN (SELECT conname FROM pg_constraint WHERE contype IN ('p', 'u'))
    """, (TABLES,))
    indexes = cur.fetchall()
    for table, name, _ in foreign_keys:
        cur.execute(f'ALTER TABLE {table} DROP CONSTRAINT "{name}"')
    for name, _ in indexes:
        cur.execute(f'DROP INDEX "{name}"')
    return foreign_keys, indexes


def restore_indexes_and_foreign_keys(cur, foreign_keys, indexes):
    for name, definition in indexes:
        with timed(f"  index {name}"):
            cur.execute(definition)
    with timed("  foreign keys"):
        for table, name, definition in foreign_keys:
            cur.execute(f'ALTER TABLE {table} ADD CONSTRAINT "{name}" {definition}')


# ---------------------------------------------------------------- podaci

def seed_brands(cur):
    copy_rows(cur, "brands", ["id", "name"], (f"{i}\t{name}\n" for i, name in enumerate(BRANDS, start=1)))
    return len(BRANDS)


def seed_users(cur):
    """id 1 = demo admin, id 2 = demo kupac, zatim kupci i admini izmesani; oko 3% kupaca nije aktivirano."""
    total = N_CUSTOMERS + N_ADMINS
    first_id, last_id = 3, total + 2
    admin_ids = set(rng.sample(range(first_id, last_id + 1), N_ADMINS))
    start = NOW - timedelta(days=3 * 365)
    span = (NOW - timedelta(minutes=10) - start).total_seconds()

    def expiry():
        return f"{rng.randint(1, 12):02d}/{rng.randint(27, 32)}"

    def rows():
        before_start = ts(start - timedelta(days=1))
        yield line(1, "admin@onlykicks.com", HASH_ADMIN12345, "Admin", "OnlyKicks", "ADMIN", "t", "avatars/1.png",
                   card_number(), "ADMIN ONLYKICKS", expiry(), before_start, NULL, NULL)
        yield line(2, "kupac@onlykicks.com", HASH_PASSWORD123, "Jelena", "Petrović", "CUSTOMER", "t", "avatars/2.png",
                   card_number(), "JELENA PETROVIC", expiry(), before_start, NULL, NULL)
        for user_id in range(first_id, last_id + 1):
            first = rng.choice(FIRST_NAMES)
            last = rng.choice(LAST_NAMES)
            role = "ADMIN" if user_id in admin_ids else "CUSTOMER"
            domain = "onlykicks.com" if role == "ADMIN" else rng.choice(EMAIL_DOMAINS)
            email = email_for(first, last, user_id, domain)
            image = f"avatars/{user_id}.png" if user_id <= 12 else NULL
            created = start + timedelta(seconds=span * (user_id - first_id) / total + rng.randint(0, 600))
            holder = f"{ascii_name(first)} {ascii_name(last)}".upper()
            active = role == "ADMIN" or user_id <= 12 or rng.random() > 0.03
            if active:
                token, expires = NULL, NULL
            else:
                token, expires = f"{rng.getrandbits(160):040x}", ts(created + timedelta(hours=24))
            yield line(user_id, email, HASH_PASSWORD123, first, last, role, "t" if active else "f", image,
                       card_number(), holder, expiry(), ts(created), token, expires)

    copy_rows(cur, "users", ["id", "email", "password_hash", "first_name", "last_name", "role", "active",
                             "profile_image_key", "card_number", "card_holder", "card_expiry", "created_at",
                             "activation_token", "activation_expires_at"], rows())
    return last_id


def seed_sneakers_and_sizes(cur):
    start = NOW - timedelta(days=2 * 365)
    span = (NOW - timedelta(hours=2) - start).total_seconds()
    sizes_by_sneaker = []

    def sneaker_rows():
        for sneaker_id in range(1, N_SNEAKERS + 1):
            sizes = rng.sample(range(33, 48), 5)
            quantities = [rng.randint(5, 40) for _ in sizes]
            sizes_by_sneaker.append((sizes, quantities))
            name = f"{rng.choice(MODELS)} {rng.choice(MATERIALS)} {rng.choice(COLORS)}"
            brand_id = rng.randint(1, len(BRANDS))
            created = start + timedelta(seconds=span * sneaker_id / N_SNEAKERS)
            yield f"{sneaker_id}\t{name}\t{brand_id}\t{sum(quantities)}\t{ts(created)}\n"

    with timed("  sneakers"):
        copy_rows(cur, "sneakers", ["id", "name", "brand_id", "total_stock", "created_at"], sneaker_rows())

    def size_rows():
        for sneaker_id, (sizes, quantities) in enumerate(sizes_by_sneaker, start=1):
            for size, quantity in sorted(zip(sizes, quantities)):
                yield f"{sneaker_id}\t{size}\t{quantity}\n"

    with timed("  sneaker sizes"):
        copy_rows(cur, "sneaker_sizes", ["sneaker_id", "size", "quantity"], size_rows())


def seed_factories(cur):
    def rows():
        for factory_id in range(1, N_FACTORIES + 1):
            city, country, streets = rng.choice(PLACES)
            name = f"{rng.choice(FACTORY_WORDS)} {rng.choice(FACTORY_KINDS)}"
            if rng.random() < 0.5:
                name += f" {city}"
            address = f"{rng.choice(streets)} {rng.randint(1, 250)}"
            yield f"{factory_id}\t{name}\t{address}\t{city}\t{country}\n"

    copy_rows(cur, "factories", ["id", "name", "address", "city", "country"], rows())


def seed_comments(cur, last_user_id):
    """
    Svaka patika ima 5 komentara: 3 korenska, odgovor na prvi i odgovor na taj odgovor.
    Patika 1 ima preko 1000 komentara, a patike 1 i 2 imaju niz odgovora dubine 5 (nivoi 0-4).
    """
    start = NOW - timedelta(days=365)
    total_estimate = N_SNEAKERS * COMMENTS_PER_SNEAKER + BIG_THREAD_COMMENTS
    span = (NOW - timedelta(minutes=5) - start).total_seconds()
    next_id = 1

    def comment(sneaker_id, parent_id, depth, text):
        nonlocal next_id
        comment_id = next_id
        next_id += 1
        created = start + timedelta(seconds=span * min(comment_id, total_estimate) / total_estimate)
        author = rng.randint(1, last_user_id)
        parent = parent_id if parent_id is not None else "\\N"
        return comment_id, f"{comment_id}\t{sneaker_id}\t{parent}\t{author}\t{depth}\t{text}\t{ts(created)}\n"

    def root_text():
        if rng.random() < 0.5:
            return rng.choice(COMMENT_SENTENCES)
        first, second = rng.sample(COMMENT_SENTENCES, 2)
        return f"{first} {second}"

    def chain(sneaker_id, length):
        parent = None
        for depth in range(length):
            text = root_text() if depth == 0 else rng.choice(REPLY_SENTENCES)
            parent, line = comment(sneaker_id, parent, depth, text)
            yield line

    def rows():
        for sneaker_id in range(1, N_SNEAKERS + 1):
            if sneaker_id == 1:
                for _ in range(BIG_THREAD_COMMENTS // 4):
                    root_id, line = comment(1, None, 0, root_text())
                    yield line
                    reply_id, line = comment(1, root_id, 1, rng.choice(REPLY_SENTENCES))
                    yield line
                    _, line = comment(1, reply_id, 2, rng.choice(REPLY_SENTENCES))
                    yield line
                    _, line = comment(1, root_id, 1, rng.choice(REPLY_SENTENCES))
                    yield line
            if sneaker_id in (1, 2):
                yield from chain(sneaker_id, 5)
                continue
            root_id, line = comment(sneaker_id, None, 0, root_text())
            yield line
            reply_id, line = comment(sneaker_id, root_id, 1, rng.choice(REPLY_SENTENCES))
            yield line
            _, line = comment(sneaker_id, reply_id, 2, rng.choice(REPLY_SENTENCES))
            yield line
            for _ in range(2):
                _, line = comment(sneaker_id, None, 0, root_text())
                yield line

    copy_rows(cur, "comments", ["id", "sneaker_id", "parent_id", "author_id", "depth", "text", "created_at"], rows())


def reset_sequences(cur):
    for table in ["users", "brands", "sneakers", "factories", "comments"]:
        cur.execute(f"SELECT setval(pg_get_serial_sequence('{table}', 'id'), (SELECT max(id) FROM {table}))")


# ---------------------------------------------------------------- slike

PALETTE = [((247, 246, 243), (17, 17, 17)), ((92, 31, 36), (247, 246, 243)), ((214, 205, 190), (60, 45, 40)),
           ((35, 52, 70), (230, 225, 215)), ((120, 130, 100), (245, 240, 230)), ((200, 80, 60), (250, 245, 235))]


def png_bytes(image):
    out = io.BytesIO()
    image.save(out, format="PNG", optimize=True)
    return out.getvalue()


def avatar_image(initials, index):
    background, ink = PALETTE[index % len(PALETTE)]
    image = Image.new("RGB", (256, 256), background)
    draw = ImageDraw.Draw(image)
    font = ImageFont.load_default(size=110)
    draw.text((128, 128), initials, fill=ink, font=font, anchor="mm")
    return png_bytes(image)


def sneaker_image(seed, variant):
    r = random.Random(seed * 10 + variant)
    background = (247, 246, 243) if variant == 0 else (232, 226, 216)
    upper = r.choice([(17, 17, 17), (92, 31, 36), (35, 52, 70), (120, 130, 100), (200, 80, 60), (214, 205, 190)])
    accent = r.choice([(247, 246, 243), (17, 17, 17), (180, 150, 110)])
    image = Image.new("RGB", (1200, 900), background)
    draw = ImageDraw.Draw(image)
    draw.ellipse((170, 700, 1030, 760), fill=tuple(max(c - 25, 0) for c in background))
    draw.rounded_rectangle((180, 610, 1020, 700), radius=40, fill=(250, 250, 248), outline=(40, 40, 40), width=4)
    draw.polygon([(210, 615), (250, 420), (420, 360), (560, 470), (760, 500), (960, 540), (1010, 615)],
                 fill=upper, outline=(30, 30, 30))
    draw.polygon([(250, 420), (420, 360), (440, 300), (300, 300), (240, 360)], fill=upper, outline=(30, 30, 30))
    draw.line([(560, 470), (930, 560)], fill=accent, width=14)
    for i in range(5):
        x = 450 + i * 40
        draw.line([(x, 400 + i * 14), (x + 30, 430 + i * 14)], fill=accent, width=8)
    draw.ellipse((300, 470, 360, 530), fill=accent)
    if variant == 1:
        image = image.transpose(Image.Transpose.FLIP_LEFT_RIGHT)
    return png_bytes(image)


def seed_images(cur):
    client = Minio(os.environ.get("MINIO_ENDPOINT", "minio:9000"), access_key=os.environ["MINIO_ROOT_USER"],
                   secret_key=os.environ["MINIO_ROOT_PASSWORD"], secure=False)
    bucket = os.environ.get("MINIO_BUCKET", "onlykicks")

    # Brisu se stare slike, da posle ponovnog punjenja ne bi ostali fajlovi bez vlasnika
    for prefix in ("avatars/", "sneakers/"):
        objects = [DeleteObject(o.object_name) for o in client.list_objects(bucket, prefix=prefix, recursive=True)]
        for error in client.remove_objects(bucket, objects):
            print("  delete failed:", error)

    cur.execute("SELECT id, first_name, last_name FROM users WHERE profile_image_key IS NOT NULL")
    for user_id, first, last in cur.fetchall():
        data = avatar_image(first[0] + last[0], user_id)
        client.put_object(bucket, f"avatars/{user_id}.png", io.BytesIO(data), len(data), content_type="image/png")

    image_rows = []
    for sneaker_id in range(1, min(N_SNEAKERS, 12) + 1):
        for position in range(2):
            key = f"sneakers/{sneaker_id}/{position}.png"
            data = sneaker_image(sneaker_id, position)
            client.put_object(bucket, key, io.BytesIO(data), len(data), content_type="image/png")
            image_rows.append(f"{sneaker_id}\t{position}\t{key}\n")
    copy_rows(cur, "sneaker_images", ["sneaker_id", "position", "image_key"], iter(image_rows))


# ---------------------------------------------------------------- main

def main():
    dsn = (f"host={os.environ.get('PGHOST', 'postgres')} dbname={os.environ['POSTGRES_DB']} "
           f"user={os.environ['POSTGRES_USER']} password={os.environ['POSTGRES_PASSWORD']}")
    print(f"Seeding: {N_CUSTOMERS} customers, {N_ADMINS} admins, {N_SNEAKERS} sneakers, "
          f"{N_FACTORIES} factories, {N_SNEAKERS * COMMENTS_PER_SNEAKER}+ comments", flush=True)
    started = time.perf_counter()

    with psycopg.connect(dsn) as conn:
        with conn.cursor() as cur:
            cur.execute("SET synchronous_commit = off")
            cur.execute("SET maintenance_work_mem = '512MB'")

            with timed("Truncate and drop indexes"):
                cur.execute(f"TRUNCATE {', '.join(TABLES)} RESTART IDENTITY CASCADE")
                foreign_keys, indexes = drop_indexes_and_foreign_keys(cur)
            with timed("Brands"):
                seed_brands(cur)
            with timed("Users"):
                last_user_id = seed_users(cur)
            with timed("Sneakers"):
                seed_sneakers_and_sizes(cur)
            with timed("Factories"):
                seed_factories(cur)
            with timed("Comments"):
                seed_comments(cur, last_user_id)
            with timed("Images (MinIO)"):
                seed_images(cur)
            with timed("Indexes and foreign keys"):
                restore_indexes_and_foreign_keys(cur, foreign_keys, indexes)
            reset_sequences(cur)
            with timed("Commit"):
                conn.commit()

    # VACUUM ne moze u transakciji; osvezava statistiku (planer) i visibility map (index-only scan)
    with psycopg.connect(dsn, autocommit=True) as conn:
        with timed("Vacuum analyze"):
            for table in TABLES:
                conn.execute(f"VACUUM ANALYZE {table}")

    print(f"Done in {time.perf_counter() - started:.1f} s", flush=True)


if __name__ == "__main__":
    main()
