# OnlyKicks

Projekat iz predmeta Internet softverske arhitekture (ISA/NVT) 2026/27: skalabilna web prodavnica patika.
Kupci pregledaju katalog i komentarišu patike, a administratori upravljaju patikama, fabrikama i korisnicima.

Za prvu kontrolnu tačku urađeno je:

- **3.1.1 Korisnici** – registracija sa profilnom slikom i platnom karticom, aktivacija preko mejla, prijava (JWT), admin pretraga korisnika
- **3.1.2 Fabrike** – CRUD sa optimističkim zaključavanjem i pretragom
- **3.1.3 Patike** – katalog sa filterima i sortiranjem, detalji, admin dodavanje/izmena/brisanje sa slikama
- **3.3.2 Komentari** – komentari i odgovori do 5 nivoa
- **3.5 Popunjavanje baze** – skripta koja puni bazu sa milion korisnika, 500.000 patika, 50.000 fabrika i 2,5 miliona komentara

## Tehnologije

| Deo | Tehnologija |
|---|---|
| Backend | Java 21, Spring Boot 3.5, Spring Security, Spring Data JPA, Maven (Maven Wrapper) |
| Baza | PostgreSQL 17, Flyway migracije, `pg_trgm` za pretragu |
| Slike (BLOB) | MinIO (S3 kompatibilan), upload preko presigned URL-a |
| Mejl | Mailpit (razvojni SMTP server sa web prikazom) |
| Keš | Redis (podignut, koristi se u kasnijim fazama) |
| Frontend | čist HTML, CSS i JavaScript, bez build koraka |
| Reverse proxy | Nginx |
| Punjenje baze | Python 3.13, psycopg 3 (COPY), Pillow |

Sve servise pokreće Docker Compose.

## Preduslovi

- Docker Desktop (sa Docker Compose v2)
- Slobodni portovi **80** i **9000**

Java, Maven i Python nisu potrebni na računaru, jer se sve gradi i pokreće u kontejnerima.

## Pokretanje

```bash
cp .env.example .env
docker compose up -d --build
```

Prvo pokretanje traje nekoliko minuta (preuzimanje slika i build backend-a). Kada se sve podigne:

| Šta | Adresa |
|---|---|
| Aplikacija (frontend) | http://localhost |
| API | http://localhost/api/... (npr. http://localhost/api/health) |
| Mailpit (pristigli mejlovi) | http://localhost/mail/ |
| MinIO (slike) | http://localhost:9000/onlykicks/... |

Spolja su otvoreni samo Nginx portovi 80 i 9000. Baza, Redis, MinIO i Mailpit su dostupni samo unutar Docker mreže.

Zaustavljanje: `docker compose down` (podaci ostaju), ili `docker compose down -v` (briše i bazu i slike).

## Punjenje baze

```bash
docker compose --profile tools run --rm seed
```

Skripta (`seed/seed.py`) briše postojeće podatke i puni bazu ispočetka, pa može da se pokrene više puta.
Na mom računaru traje oko **1 minut** (62 s): korisnici ~11 s, patike ~10 s, komentari ~13 s, indeksi ~25 s.

Šta se ubacuje:

- 16 brendova
- 1.000.000 kupaca i 10.000 administratora (svi aktivni)
- 500.000 patika, svaka sa 5 različitih veličina (EU 33–47) i bar 5 pari po veličini
- 50.000 fabrika
- 5 komentara po patici (sa odgovorima); patika 1 ima preko 1000 komentara, a patike 1 i 2 imaju niz odgovora dubine 5
- slike za prvih 12 korisnika i prvih 12 patika (ostali su bez slike)

Kako radi: podaci se šalju naredbom `COPY` u paketima od 50.000 redova, a ne `INSERT`-om red po red.
Indeksi i strani ključevi se pre punjenja uklone, a posle se ponovo naprave. Sve je u jednoj transakciji,
pa ako nešto pukne, baza ostaje kakva je bila. Svi generisani korisnici imaju istu, unapred izračunatu
BCrypt vrednost za lozinku `Password123`, jer bi heširanje milion puta trajalo satima.

Za brzu probu sa 1% podataka: `SEED_SCALE=0.01 docker compose --profile tools run --rm seed`

## Demo nalozi

| Uloga | Email | Lozinka |
|---|---|---|
| Administrator | admin@onlykicks.com | Admin12345 |
| Kupac | kupac@onlykicks.com | Password123 |

Admin nalog postoji i bez punjenja baze (ubacuje ga Flyway migracija). Administratori ne mogu da se registruju
preko aplikacije. Svi korisnici iz seed-a imaju lozinku `Password123` (npr. pretraži ih na admin stranici).

## Registracija i aktivacija

1. Na http://localhost/auth.html popuni formu i dodaj profilnu sliku.
2. Otvori http://localhost/mail/ i klikni na link iz mejla "Activate your OnlyKicks account".
3. Prijavi se.

Link važi 24 sata. Ako istekne, može se tražiti novi link ili se ponovo registrovati istim emailom.

## Struktura projekta

```
backend/          Spring Boot aplikacija (Dockerfile, mvnw, src/)
  src/main/resources/db/migration/   Flyway migracije (šema baze)
frontend/         HTML, CSS i JS; servira ga Nginx
nginx/            konfiguracija Nginx-a
minio/init.sh     pravi bucket, javno čitanje za avatars/ i sneakers/, brisanje tmp/ posle 1 dana
seed/             skripta za punjenje baze
docs/API.md       ugovor između frontenda i backend-a
docker-compose.yml
```

## Kako su rešeni zahtevi

- **Lozinke** se čuvaju kao BCrypt heš.
- **JWT** je potpisan HS256 ključem iz `.env` i sadrži `sub`, `role` i `exp` (8 sati). Svaki `/api/admin/**`
  zahtev se proverava na serveru, ne samo na frontendu.
- **Slike** ne prolaze kroz backend: backend izda presigned URL, a browser šalje sliku direktno u MinIO,
  u `tmp/`. Posle uspešnog čuvanja backend je premesti u trajnu putanju. Ono što ostane u `tmp/` MinIO
  sam briše posle jednog dana, pa nema slika bez vlasnika. Kad se patika obriše ili joj se ukloni slika,
  fajl se briše asinhrono, posle commit-a.
- **Mejl za aktivaciju** se ne šalje u niti zahteva. Upisuje se u tabelu `mail_outbox` u istoj transakciji
  kao i korisnik, a poseban zakazani posao šalje mejlove u paketima i ponavlja neuspele. Spor ili nedostupan
  mejl server tako ne usporava registraciju, a ništa se ne gubi ako aplikacija padne.
- **Pretraga** (korisnici, patike, fabrike) radi se na serveru. Za delimično poklapanje koristi se trigram
  indeks (`pg_trgm`), a za upite od 1–2 znaka prefiks pretraga po btree indeksu. Paginacija je preko
  kursora (keyset), nikad preko OFFSET-a. Broj rezultata bez filtera se čita iz statistike tabele, a sa
  filterima se broji do 10.000.
- **Optimistic locking** (`@Version`) kod fabrika i patika: ako je neko u međuvremenu sačuvao izmenu,
  dobija se 409 sa trenutnim stanjem.
- **Komentari** se učitavaju jednim rekurzivnim upitom (`WITH RECURSIVE`), a stablo se sklapa u Javi.

## Frontend

Frontend je u folderu `frontend/` i ne treba ga posebno pokretati, jer ga servira Nginx na http://localhost.
U `frontend/js/config.js` postoji i demo režim (`MOCK: true`) koji radi bez backend-a, sa izmišljenim podacima.

| Stranica | Fajl |
|---|---|
| Katalog | `frontend/index.html` |
| Detalji patike i komentari | `frontend/sneaker.html?id=1` |
| Registracija i prijava | `frontend/auth.html` |
| Aktivacija naloga | `frontend/activate.html?token=...` |
| Admin: korisnici | `frontend/admin/users.html` |
| Admin: fabrike | `frontend/admin/factories.html` |
| Admin: nova patika / izmena | `frontend/admin/sneaker-form.html` |

## Student

- Ime i prezime:
- Broj indeksa:
