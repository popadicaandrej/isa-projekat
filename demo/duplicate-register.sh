#!/bin/bash
# Dve registracije istog emaila u isto vreme: tacno jedna uspe (jedinstveni indeks nad lower(email)).
source "$(dirname "$0")/lib.sh"

EMAIL="duplikat.$(date +%s)@example.com"
OUT=$(mktemp -d)

step "Dve slike za dve registracije"
KEY_A=$(upload_avatar)
KEY_B=$(upload_avatar)
echo "$KEY_A"
echo "$KEY_B"

step "Dve registracije ($EMAIL) poslate paralelno"
curl -s -o "$OUT/A.json" -w "%{http_code}" -H "$JSON" -d "$(register_body "$EMAIL" "$KEY_A")" "$API/auth/register" > "$OUT/A.status" &
curl -s -o "$OUT/B.json" -w "%{http_code}" -H "$JSON" -d "$(register_body "${EMAIL^^}" "$KEY_B")" "$API/auth/register" > "$OUT/B.status" &
wait
for who in A B; do
  echo "Registracija $who -> HTTP $(cat "$OUT/$who.status")  $(cat "$OUT/$who.json")"
done

step "Broj korisnika sa tim emailom (ocekuje se 1)"
sql "SELECT count(*) FROM users WHERE lower(email) = lower('$EMAIL')"
rm -rf "$OUT"
