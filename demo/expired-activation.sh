#!/bin/bash
# Istekao link za aktivaciju vraca 410, a ponovna registracija istim emailom prolazi.
source "$(dirname "$0")/lib.sh"

EMAIL="istekao.$(date +%s)@example.com"

step "Registracija $EMAIL"
curl -s -w "\nHTTP %{http_code}\n" -H "$JSON" -d "$(register_body "$EMAIL" "$(upload_avatar)")" "$API/auth/register"

step "Link iz mejla (Mailpit)"
LINK=""
for i in $(seq 1 15); do
  sleep 1
  ID=$(curl -s "http://localhost/mail/api/v1/search?query=to:$EMAIL" | json ID)
  [ -n "$ID" ] && LINK=$(curl -s "http://localhost/mail/api/v1/message/$ID" | grep -o 'http://localhost/activate.html?token=[A-Za-z0-9_-]*' | head -1)
  [ -n "$LINK" ] && break
done
echo "$LINK"
TOKEN=${LINK#*token=}

step "Simuliramo da su prosla 24 sata (rok linka pomeramo u proslost)"
sql "UPDATE users SET activation_expires_at = now() - interval '1 minute' WHERE email = '$EMAIL'"

step "Aktivacija istekli linkom (ocekuje se 410)"
curl -s -w "\nHTTP %{http_code}\n" "$API/auth/activate?token=$TOKEN"

step "Ponovna registracija istim emailom (ocekuje se 201, stari neaktivni nalog se uklanja)"
curl -s -w "\nHTTP %{http_code}\n" -H "$JSON" -d "$(register_body "$EMAIL" "$(upload_avatar)")" "$API/auth/register"

step "U bazi je jedan nalog sa tim emailom, sa novim tokenom"
sql "SELECT id, active, activation_expires_at > now() AS link_vazi FROM users WHERE email = '$EMAIL'"

step "Aktivacija novim tokenom (ocekuje se 200)"
NEW_TOKEN=$(sql "SELECT activation_token FROM users WHERE email = '$EMAIL'" | tr -d '\r')
curl -s -w "\nHTTP %{http_code}\n" "$API/auth/activate?token=$NEW_TOKEN"
