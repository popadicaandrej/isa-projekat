#!/bin/bash
set -e

for i in $(seq 1 30); do
  mc alias set local http://minio:9000 "$MINIO_ROOT_USER" "$MINIO_ROOT_PASSWORD" && break
  sleep 2
done
mc mb --ignore-existing "local/$MINIO_BUCKET"

mc anonymous set download "local/$MINIO_BUCKET/avatars"
mc anonymous set download "local/$MINIO_BUCKET/sneakers"

# Ono sto ostane u tmp/ (slika uploadovana, a registracija/cuvanje nije zavrseno) brise se posle 1 dana
if ! mc ilm rule ls "local/$MINIO_BUCKET" 2>/dev/null | grep -q "tmp/"; then
  mc ilm rule add --prefix "tmp/" --expire-days 1 "local/$MINIO_BUCKET"
fi

mc anonymous list "local/$MINIO_BUCKET"
mc ilm rule ls "local/$MINIO_BUCKET"
echo "MinIO bucket $MINIO_BUCKET is ready"
