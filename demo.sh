#!/usr/bin/env bash
# Runs the demo from plan.md §11 against the Nginx gateway.
# Usage: ./demo.sh [base-url]   (default http://localhost)
set -euo pipefail
BASE="${1:-http://localhost}"
SUFFIX="$(date +%s)"   # keeps emails unique across reruns

post() { curl -sSf -X POST "$BASE$1" -H 'Content-Type: application/json' -d "$2"; }
get()  { curl -sSf "$BASE$1"; }
id()   { sed -E 's/^\{"id":([0-9]+).*/\1/'; }
step() { printf '\n\033[1m== %s\033[0m\n' "$1"; }

step "1. Create users Asha, Ravi, Meera"
ASHA=$(post /api/users "{\"name\":\"Asha\",\"email\":\"asha$SUFFIX@example.com\"}" | id)
RAVI=$(post /api/users "{\"name\":\"Ravi\",\"email\":\"ravi$SUFFIX@example.com\"}" | id)
MEERA=$(post /api/users "{\"name\":\"Meera\",\"email\":\"meera$SUFFIX@example.com\"}" | id)
echo "Asha=$ASHA Ravi=$RAVI Meera=$MEERA"

step "2. Create group 'Goa Trip' and add all three"
GROUP=$(post /api/groups "{\"name\":\"Goa Trip\",\"createdBy\":$ASHA}" | id)
post /api/groups/$GROUP/members "{\"userId\":$RAVI}" >/dev/null
post /api/groups/$GROUP/members "{\"userId\":$MEERA}"; echo

step "3. Asha pays 900 for dinner, split 3 ways"
post /api/expenses "{\"groupId\":$GROUP,\"paidBy\":$ASHA,\"amount\":900,\"description\":\"Dinner\",\"participants\":[$ASHA,$RAVI,$MEERA]}"; echo

step "4. Ravi pays 300 for a cab, split 3 ways"
post /api/expenses "{\"groupId\":$GROUP,\"paidBy\":$RAVI,\"amount\":300,\"description\":\"Cab\",\"participants\":[$ASHA,$RAVI,$MEERA]}"; echo

step "5. Balances (expect Asha +500, Ravi -100, Meera -400)"
get /api/expenses/groups/$GROUP/balances; echo

step "6. Simplify (expect Meera -> Asha 400, Ravi -> Asha 100)"
get /api/expenses/groups/$GROUP/simplify; echo

step "7. Meera pays Asha 400, then balances again"
post /api/settlements "{\"groupId\":$GROUP,\"fromUser\":$MEERA,\"toUser\":$ASHA,\"amount\":400}"; echo
get /api/expenses/groups/$GROUP/balances; echo

step "8. Expense with a non-member (expect 400)"
OUTSIDER=$(post /api/users "{\"name\":\"Outsider\",\"email\":\"out$SUFFIX@example.com\"}" | id)
curl -sS -w '\nHTTP %{http_code}\n' -X POST "$BASE/api/expenses" -H 'Content-Type: application/json' \
  -d "{\"groupId\":$GROUP,\"paidBy\":$ASHA,\"amount\":100,\"description\":\"Snacks\",\"participants\":[$ASHA,$OUTSIDER]}"
