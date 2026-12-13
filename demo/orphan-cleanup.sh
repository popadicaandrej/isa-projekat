#!/bin/bash
# Slika uploadovana u tmp/ bez registracije backend brise posle TMP_MAX_AGE_MINUTES (u .env, za demo 2 minuta).
source "$(dirname "$0")/lib.sh"

step "Upload slike u tmp/, bez registracije (korisnik je odustao)"
KEY=$(upload_avatar)
NAME=${KEY#tmp/}
echo "kljuc: $KEY"

step "Objekat postoji u tmp/"
bucket_ls tmp/ | grep "$NAME"

step "Cekamo da ga zakazani posao obrise (proverava svakih 30 s, brise starije od TMP_MAX_AGE_MINUTES)"
start=$(date +%s)
while true; do
  sleep 15
  elapsed=$(( $(date +%s) - start ))
  if bucket_ls tmp/ | grep -q "$NAME"; then
    echo "  ${elapsed} s: jos postoji"
  else
    echo "  ${elapsed} s: OBRISAN"
    break
  fi
  if [ "$elapsed" -gt 420 ]; then
    echo "  nije obrisan ni posle 7 minuta - proveri TMP_MAX_AGE_MINUTES u .env"
    exit 1
  fi
done

step "Log backend-a"
docker compose logs backend --since 10m | grep "Tmp cleanup" | tail -3
