#!/bin/bash
# MinIO je ugasen: registracija vraca jasnu gresku i u bazi ne ostaje nijedan korisnik.
source "$(dirname "$0")/lib.sh"

EMAIL="storage.down.$(date +%s)@example.com"

step "Slika se uploaduje u tmp/ dok MinIO radi"
KEY=$(upload_avatar)
echo "kljuc: $KEY"

step "Gasimo MinIO"
docker compose stop minio

step "Registracija ($EMAIL) dok je MinIO ugasen"
curl -s -w "\nHTTP %{http_code}\n" -H "$JSON" -d "$(register_body "$EMAIL" "$KEY")" "$API/auth/register"

step "Broj korisnika sa tim emailom u bazi (ocekuje se 0)"
sql "SELECT count(*) FROM users WHERE email = '$EMAIL'"

step "Upload nove slike dok je MinIO ugasen (browser salje fajl na port 9000)"
size=$(wc -c < "$SAMPLE" | tr -d ' ')
url=$(curl -s -H "$JSON" -d "{\"purpose\":\"avatar\",\"contentType\":\"image/png\",\"fileName\":\"a.png\",\"size\":$size}" \
  "$API/storage/upload-url" | json uploadUrl)
curl -s -o /dev/null -w "PUT slike -> HTTP %{http_code}\n" -X PUT -H "Content-Type: image/png" --data-binary "@$SAMPLE" "$url"

step "Palimo MinIO"
docker compose start minio
for i in $(seq 1 30); do
  curl -sf http://localhost:9000/minio/health/live > /dev/null && break
  sleep 2
done
echo "MinIO radi"

step "Ista registracija sada prolazi"
curl -s -w "\nHTTP %{http_code}\n" -H "$JSON" -d "$(register_body "$EMAIL" "$KEY")" "$API/auth/register"
sleep 2
echo "Korisnik u bazi (id | email | aktivan - ceka aktivaciju | kljuc slike):"
sql "SELECT id, email, active, profile_image_key FROM users WHERE email = '$EMAIL'"
