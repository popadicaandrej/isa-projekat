#!/bin/bash
# Dva admina menjaju istu fabriku u isto vreme, sa istom verzijom: prvi uspe, drugi dobije 409.
source "$(dirname "$0")/lib.sh"

TOKEN=$(admin_token)
AUTH="Authorization: Bearer $TOKEN"
OUT=$(mktemp -d)

step "Nova fabrika"
res=$(curl -s -H "$AUTH" -H "$JSON" \
  -d '{"name":"Demo Footwear","address":"Bulevar oslobodjenja 10","city":"Novi Sad","country":"Serbia"}' \
  "$API/admin/factories")
echo "$res"
ID=$(echo "$res" | json id)
VERSION=$(echo "$res" | json version)

step "Dve izmene fabrike $ID sa istom verzijom ($VERSION), poslate paralelno"
for who in A B; do
  curl -s -o "$OUT/$who.json" -w "%{http_code}" -X PUT -H "$AUTH" -H "$JSON" \
    -d "{\"name\":\"Demo Footwear - izmena $who\",\"address\":\"Bulevar oslobodjenja 10\",\"city\":\"Novi Sad\",\"country\":\"Serbia\",\"version\":$VERSION}" \
    "$API/admin/factories/$ID" > "$OUT/$who.status" &
done
wait
for who in A B; do
  echo "Izmena $who -> HTTP $(cat "$OUT/$who.status")"
  echo "  $(cat "$OUT/$who.json")"
done

step "Stanje u bazi (sacuvana je samo jedna izmena, verzija je porasla za 1)"
sql "SELECT id, name, version FROM factories WHERE id = $ID"

step "Brisanje demo fabrike"
curl -s -o /dev/null -w "DELETE -> HTTP %{http_code}\n" -X DELETE -H "$AUTH" "$API/admin/factories/$ID"
rm -rf "$OUT"
