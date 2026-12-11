# OnlyKicks – frontend

Frontend za projekat iz predmeta ISA (NVT) 2026/27: skalabilna prodavnica patika.
Napisan je u čistom HTML-u, CSS-u i JavaScript-u, bez framework-a i bez build koraka.

## Šta je unutra

| Stranica | Fajl | Opis |
|---|---|---|
| Katalog | `frontend/index.html` | Pretraga, filteri (brend, veličina, na stanju), sortiranje, paginacija |
| Detalji patike | `frontend/sneaker.html?id=1` | Galerija slika, veličine sa stanjem, komentari do 5 nivoa, admin izmena i brisanje |
| Registracija i prijava | `frontend/auth.html` | Profilna slika, platna kartica, prijava |
| Aktivacija naloga | `frontend/activate.html?token=...` | Stranica na koju vodi link iz mejla |
| Admin: korisnici | `frontend/admin/users.html` | Pretraga i filteri (uloga, status, datum registracije) |
| Admin: fabrike | `frontend/admin/factories.html` | Pravljenje, izmena (sa upozorenjem na konflikt), brisanje i pretraga |
| Admin: patika | `frontend/admin/sneaker-form.html` | Nova patika, a sa `?id=` izmena postojeće |
| Admin: proizvodnja | `frontend/admin/production.html` | Grafana grafik za 1 dan, 3 dana, nedelju, mesec, 6 meseci i godinu, uz filter po patici |

```
frontend/css/styles.css      boje, fontovi i svi stilovi
frontend/js/config.js        MOCK režim, adresa API-ja i Grafane
frontend/js/api.js           svi pozivi ka backend-u i upload slika
frontend/js/auth.js          JWT token i provera uloge
frontend/js/ui.js            header, admin meni, pomoćne funkcije
frontend/js/mock.js          lažni backend za demo režim
frontend/js/pages/*.js       logika za svaku stranicu
docs/API.md                  tačan opis API-ja koji backend treba da napravi
```

## Pokretanje

Treba ti samo bilo koji statički server, jer se stranice ne mogu otvoriti direktno iz fajla (`file://`). Pokreni ga iz foldera `frontend/`:

```bash
python3 -m http.server 5173
# ili: npx serve -l 5173 .
```

Zatim otvori http://localhost:5173

### Demo režim (bez backend-a)

U `frontend/js/config.js` se postavi `MOCK: true`, pa ceo frontend radi sa izmišljenim podacima.
- Prijava: bilo koji email i lozinka od najmanje 8 znakova. Ako email sadrži `admin` (npr. `admin@onlykicks.com`), prijavljuješ se kao admin.
- Posle registracije, na ekranu se pojavi link za aktivaciju (umesto pravog mejla).
- Izmene traju dok je tab otvoren (čuvaju se u `sessionStorage`).

### Sa pravim backend-om

1. U `frontend/js/config.js` je podešeno `MOCK: false`.
2. Backend mora da poštuje ugovor iz [`docs/API.md`](docs/API.md).
3. Po specifikaciji, frontend servira Nginx, koji je i reverse proxy za backend. Primer:

```nginx
upstream backend {
  server backend-1:8080;
  server backend-2:8080;
}

server {
  listen 80;
  root /usr/share/nginx/html;          # ovde se kopira folder frontend/
  location / { try_files $uri $uri/ /index.html; }
  location /api/ { proxy_pass http://backend; }
  location /grafana/ { proxy_pass http://grafana:3000; proxy_set_header Host $http_host; }
}
```

## Dizajn

- **Boje:** slonovača `#F7F6F3`, crna `#111111`, akcentna bordo `#5C1F24`. Sve su definisane u `frontend/css/styles.css` (`:root`).
- **Fontovi:** Instrument Serif za naslove i Manrope za tekst (Google Fonts).
- **Jezik:** interfejs je na engleskom, veličine su EU 33–47.

## Studenti

- Ime i prezime, broj indeksa – uloga na projektu
