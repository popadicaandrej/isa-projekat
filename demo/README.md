# Demo scenariji

Skripte pokazuju granične slučajeve. Pokreću se iz korena projekta (Git Bash na Windows-u), dok aplikacija radi
(`docker compose up -d`). Potrebni su samo `bash`, `curl` i `docker`.

```bash
bash demo/concurrent-edit.sh
bash demo/run-all.sh        # sve redom, traje oko 4 minuta
```

| Skripta | Šta pokazuje | Šta se očekuje |
|---|---|---|
| `concurrent-edit.sh` | Dve izmene iste fabrike sa istom verzijom, poslate paralelno | Jedna dobije 200, druga 409 sa trenutnim stanjem (`current`); u bazi je verzija veća za 1 |
| `duplicate-register.sh` | Dve registracije istog emaila u isto vreme (drugi email velikim slovima) | Jedna 201, druga 409; u bazi tačno 1 korisnik |
| `expired-activation.sh` | Link za aktivaciju kome je istekao rok (rok se u bazi pomeri u prošlost) | Aktivacija 410, ponovna registracija istim emailom 201, novi link 200 |
| `storage-down.sh` | Registracija dok je MinIO ugašen (`docker compose stop minio`) | 503 sa jasnom porukom, 0 korisnika u bazi, upload slike 502; posle `start` ista registracija prolazi |
| `orphan-cleanup.sh` | Slika uploadovana u `tmp/`, a registracija nije završena | Objekat postoji, pa ga posle `TMP_MAX_AGE_MINUTES` (2 min u `.env`) briše zakazani posao; u logu backend-a piše koliko je obrisano |

Napomene:

- `orphan-cleanup.sh` čeka 2–3 minuta: posao se pokreće svakih 30 s i briše objekte starije od 2 minuta.
- Ako premeštanje slike iz `tmp/` posle commit-a ne uspe (MinIO padne baš tada), zadatak ostaje u tabeli
  `image_moves` i backend ga ponavlja dok ne uspe. Korisniku se ključ slike upisuje tek kad je fajl premešten,
  pa nikad nema ključ slike koja ne postoji. Slike koje čekaju premeštanje se ne brišu kao siročad.
- `concurrent-edit.sh` koristi demo admin nalog (`admin@onlykicks.com`).
- `expired-activation.sh` i `storage-down.sh` čitaju bazu preko `docker compose exec postgres psql`, jer baza nije izložena spolja.
