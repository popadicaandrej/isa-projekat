#!/bin/bash
# Pokrece sve demo skripte redom (orphan-cleanup traje 2-3 minuta zbog cekanja).
cd "$(dirname "$0")/.." || exit 1

for script in concurrent-edit duplicate-register expired-activation storage-down orphan-cleanup; do
  echo
  echo "################ $script ################"
  bash "demo/$script.sh"
done
