# OnlyKicks – API ugovor između frontenda i backend-a

Frontend (`js/api.js`) šalje sve zahteve na `/api` (podešava se u `js/config.js`).
Backend mora da poštuje ovaj ugovor da bi frontend radio bez izmena.
Demo režim (`js/mock.js`) se ponaša tačno ovako, pa je on i živ primer odgovora.

## Opšta pravila

- Format: JSON, `Content-Type: application/json`.
- Autentikacija: `Authorization: Bearer <JWT>`. JWT payload mora da ima `sub` (id korisnika), `role` (`CUSTOMER` ili `ADMIN`) i `exp`.
- Greška: HTTP status + telo `{ "message": "Tekst koji se prikazuje korisniku" }`.
- Statusi koje frontend posebno obrađuje: `400` validacija, `401` nije prijavljen ili pogrešna lozinka, `403` nema pravo ili nalog nije aktiviran, `404` ne postoji, `409` konflikt (optimistic locking), `410` istekao link za aktivaciju.
- Paginacija je preko kursora (keyset), ne preko broja strane:
  - zahtev: `?cursor=<string>&limit=<broj>`, bez `cursor` za prvu stranu
  - odgovor: `{ "items": [...], "nextCursor": "string ili null", "total": broj (opciono) }`
  - `nextCursor` je neproziran string (npr. poslednji id na strani). `null` znači da nema sledeće strane.
- Svi `/api/admin/**` zahtevi zahtevaju ulogu `ADMIN` (provera na serveru, ne samo na klijentu).
- Datumi su u ISO 8601 formatu (`2026-12-10T12:00:00Z`).

## Upload fajlova (BLOB skladište)

Fajlovi NE prolaze kroz backend. Backend izda presigned URL, a browser direktno šalje fajl u skladište (MinIO/S3).

### `POST /api/storage/upload-url`
Javno za `purpose: "avatar"` (registracija), samo ADMIN za `purpose: "sneaker"`.
```json
// zahtev
{ "purpose": "avatar" | "sneaker", "contentType": "image/png", "fileName": "a.png", "size": 12345 }
// odgovor 200
{ "key": "tmp/2f3c...-a.png", "uploadUrl": "http://localhost:9000/onlykicks/tmp/...?X-Amz-Signature=...", "previewUrl": null }
```
Frontend zatim šalje `PUT uploadUrl` sa telom fajla i zaglavljem `Content-Type`.
Dobijeni `key` se šalje uz registraciju ili čuvanje patike. Backend tada prebaci objekat iz `tmp/` u trajnu putanju. Ono što ostane u `tmp/` treba automatski da se briše (pravilo životnog ciklusa u bucket-u), da ne bi bilo siročadi.

## Autentikacija

### `POST /api/auth/register`
```json
{
  "firstName": "Marko", "lastName": "Petrović",
  "email": "marko@example.com", "password": "min 8 znakova",
  "profileImageKey": "tmp/...",
  "card": { "number": "4242424242424242", "holder": "MARKO PETROVIC", "expiry": "12/30" }
}
```
- `201` → `{ "message": "Check your inbox to activate your account." }`. Nalog je neaktivan dok se ne aktivira. Šalje se mejl sa linkom `<frontend>/activate.html?token=<token>`.
- `409` ako aktivan nalog sa tim emailom već postoji. Ako postoji NEAKTIVAN nalog čiji je link istekao, registracija treba da uspe (stari se zameni), da korisnik ne bi bio trajno blokiran.
- `400` za neispravne podatke (kartica: tačno 16 cifara, `expiry` u formatu `MM/YY`).

### `GET /api/auth/activate?token=...`
- `200` → `{ "message": "Account activated." }`
- `404` nepostojeći token, `410` istekao token.

### `POST /api/auth/resend-activation`
`{ "email": "..." }` → `202`. Odgovor je isti bez obzira da li nalog postoji.

### `POST /api/auth/login`
```json
// zahtev
{ "email": "...", "password": "..." }
// odgovor 200
{ "token": "<JWT>", "user": { "id": 1, "firstName": "Marko", "lastName": "Petrović", "email": "...", "role": "CUSTOMER", "avatarUrl": "http://localhost:9000/onlykicks/avatars/1.png" } }
```
- `401` pogrešan email ili lozinka, `403` nalog nije aktiviran.

## Brendovi (proizvođači)

### `GET /api/brands`
`[{ "id": 1, "name": "Maison Aurel" }, ...]`. Unapred popunjeni u bazi, nema CRUD-a.

## Patike

### `GET /api/sneakers` (javno)
Query: `q` (delimično poklapanje naziva ili brenda), `brandId`, `size` (33–47, samo ako je na stanju), `inStock=true`, `sort` (`newest` | `name` | `stock`), `cursor`, `limit`.
```json
{
  "items": [
    { "id": 1, "name": "Court Low Nappa", "brand": "Maison Aurel",
      "coverImageUrl": "http://... ili null", "sizes": [40, 41, 42, 43, 44], "lowStock": true }
  ],
  "nextCursor": "12", "total": 500000
}
```
`sizes` su najviše 5 veličina koje su na stanju (top 5). `lowStock` je `true` ako neka veličina ima 1–3 para. Kada je `coverImageUrl` null, frontend crta siluetu patike.

### `GET /api/sneakers/{id}` (javno)
```json
{
  "id": 1, "name": "Court Low Nappa", "reference": "OK-0041801",
  "brand": { "id": 1, "name": "Maison Aurel" },
  "images": [{ "key": "sneakers/1/a.png", "url": "http://..." }],
  "sizes": [{ "size": 40, "quantity": 6 }, { "size": 41, "quantity": 0 }],
  "version": 3
}
```
`404` ako ne postoji.

### `POST /api/admin/sneakers`
```json
{ "name": "...", "brandId": 1, "sizes": [{ "size": 40, "quantity": 10 }], "imageKeys": ["tmp/...", "tmp/..."] }
```
Najmanje 1 veličina i najmanje 2 slike. Sve se upisuje u jednoj transakciji. Odgovor `201` → `{ "id": 123 }`.

### `PUT /api/admin/sneakers/{id}`
Isto telo kao POST, plus `"version": 3`. `imageKeys` sadrži ključeve slika koje ostaju (postojeći trajni ključevi) i nove `tmp/` ključeve, redom kojim se prikazuju. Prva slika je naslovna.
- `200` → ceo objekat kao kod `GET /api/sneakers/{id}`.
- `409` ako se `version` ne poklapa: `{ "message": "...", "current": { ...trenutno stanje kao GET... } }`.
- `404` ako patika ne postoji.
- Slike koje su uklonjene brišu se iz skladišta asinhrono, posle uspešnog čuvanja.

### `DELETE /api/admin/sneakers/{id}`
`204`, ili `404` ako ne postoji (admin ne sme da dobije „uspeh” za nepostojeću patiku). Brišu se i slike (asinhrono) i komentari.

## Komentari

Objekat komentara:
```json
{
  "id": 10, "text": "...", "createdAt": "...", "editedAt": "... ili null", "depth": 0,
  "author": { "id": 2, "name": "Jovana Nikolić", "initials": "JN", "avatarUrl": null, "admin": false },
  "canEdit": true, "canDelete": true,
  "replies": [ /* isti oblik, rekurzivno */ ]
}
```
`depth` ide od 0 (koren) do 4, što je ukupno 5 nivoa. `canEdit` je `true` samo za autora. `canDelete` je `true` za autora i za admina.

### `GET /api/sneakers/{id}/comments?cursor=&limit=10` (javno, a uz token se popunjavaju `canEdit`/`canDelete`)
Vraća korenske komentare, najnovije prve, svaki sa celim stablom odgovora (`replies` su takođe najnoviji prvi).
`total` = ukupan broj komentara na patici (svi nivoi).

### `POST /api/sneakers/{id}/comments` (prijavljen korisnik)
`{ "text": "...", "parentId": 10 }`. Bez `parentId` je novi korenski komentar. `201` → objekat komentara.
`400` ako bi odgovor bio dublji od 5. nivoa, `404` ako roditelj ne postoji.

### `PUT /api/comments/{id}` (samo autor)
`{ "text": "..." }` → objekat komentara sa postavljenim `editedAt`. `403` ako nije autor.

### `DELETE /api/comments/{id}` (autor ili admin)
`204`. Briše komentar i sve odgovore ispod njega (kaskadno).

## Admin: korisnici

### `GET /api/admin/users`
Query: `q` (delimično poklapanje imena, prezimena ili emaila), `role` (`CUSTOMER`|`ADMIN`), `status` (`ACTIVE`|`PENDING`), `joinedWithinDays` (npr. 7, 30, 365), `cursor`, `limit`.
Filtriranje se radi na serveru. Mora da radi brzo i sa 1.000.000 korisnika.
```json
{ "items": [{ "id": 1, "firstName": "...", "lastName": "...", "email": "...", "role": "CUSTOMER", "active": true,
  "createdAt": "...", "cardLast4": "4821", "avatarUrl": null }], "nextCursor": "...", "total": 3418 }
```

## Admin: fabrike

Objekat: `{ "id": 1, "name": "...", "address": "...", "city": "...", "country": "...", "version": 0 }`

- `GET /api/admin/factories?q=&country=&city=&cursor=&limit=` → stranica fabrika (`q` = naziv ili adresa, delimično poklapanje).
- `POST /api/admin/factories` `{ name, address, city, country }` → `201` + objekat.
- `PUT /api/admin/factories/{id}` `{ name, address, city, country, version }` → `200` + objekat. Ako se `version` ne poklapa, vraća se `409` `{ "message": "...", "current": { ...objekat... } }`. Ako fabrika ne postoji, `404`.
- `DELETE /api/admin/factories/{id}` → fizičko brisanje, `204`. Ako ne postoji, `404`.

## Admin: proizvodnja (Grafana)

Frontend ugrađuje Grafana panel u `iframe`:
```
/grafana/d-solo/production/production?orgId=1&from=now-<period>&to=now&var-sneaker=<sneakerId ili prazno>&panelId=1&theme=light
```
- `<period>` je jedno od `1d`, `3d`, `7d`, `30d`, `6M`, `1y`.
- Dashboard mora imati UID `production`, promenljivu `sneaker` (prazna vrednost = sve patike) i panel sa `id: 1` koji prikazuje broj proizvedenih pari iz InfluxDB-a.
- Grafana mora dozvoliti ugrađivanje (`GF_SECURITY_ALLOW_EMBEDDING=true`) i biti servirana na `/grafana/` iza Nginx-a.
