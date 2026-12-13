#!/bin/bash
# Zajednicke funkcije za demo skripte. Skripte se pokrecu iz korena projekta: bash demo/<ime>.sh

cd "$(dirname "$0")/.." || exit 1

API=http://localhost/api
SAMPLE=demo/sample.png
JSON="Content-Type: application/json"

# Vrednost polja iz JSON odgovora (prvo pojavljivanje), npr: echo "$res" | json token
json() {
  sed -n "s/.*\"$1\":\"\{0,1\}\([^\",}]*\).*/\1/p" | head -1
}

step() {
  echo
  echo "== $*"
}

login() {
  curl -s -H "$JSON" -d "{\"email\":\"$1\",\"password\":\"$2\"}" "$API/auth/login" | json token
}

admin_token() {
  login admin@onlykicks.com Admin12345
}

# Upload slike u tmp/ preko presigned URL-a (kao browser); ispisuje kljuc objekta
upload_avatar() {
  local size res url key
  size=$(wc -c < "$SAMPLE" | tr -d ' ')
  res=$(curl -s -H "$JSON" \
    -d "{\"purpose\":\"avatar\",\"contentType\":\"image/png\",\"fileName\":\"demo.png\",\"size\":$size}" \
    "$API/storage/upload-url")
  url=$(echo "$res" | json uploadUrl)
  key=$(echo "$res" | json key)
  curl -s -o /dev/null -X PUT -H "Content-Type: image/png" --data-binary "@$SAMPLE" "$url"
  echo "$key"
}

register_body() {
  echo "{\"firstName\":\"Demo\",\"lastName\":\"Korisnik\",\"email\":\"$1\",\"password\":\"Password123\",\"profileImageKey\":\"$2\",\"card\":{\"number\":\"4539578763621486\",\"holder\":\"DEMO KORISNIK\",\"expiry\":\"12/29\"}}"
}

# SQL upit nad bazom u kontejneru (baza nije izlozena spolja)
sql() {
  docker compose exec -T postgres sh -c 'psql -U "$POSTGRES_USER" -d "$POSTGRES_DB" -tAc "$1"' sh "$1"
}

# Sadrzaj dela bucket-a (npr. tmp/), preko MinIO klijenta iz minio-init slike
bucket_ls() {
  docker compose run --rm --no-deps --entrypoint bash minio-init -c \
    'mc alias set local http://minio:9000 "$MINIO_ROOT_USER" "$MINIO_ROOT_PASSWORD" >/dev/null && mc ls "local/$MINIO_BUCKET/'"$1"'"' 2>/dev/null
}
