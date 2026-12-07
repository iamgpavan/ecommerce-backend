#!/usr/bin/env bash
# End-to-end check through the API gateway: signup -> login -> cart -> checkout ->
# pay (mock gateway) -> order PAID, then a failed payment that must put stock back.
# Needs: the stack running (docker compose --profile app up), curl, python3.
set -euo pipefail

BASE=${BASE_URL:-http://localhost:8080}
MAILPIT=${MAILPIT_URL:-http://localhost:8025}
EMAIL="e2e-$(date +%s)@example.com"
PASSWORD="s3cret-pass"

json() { python3 -c "import sys,json; d=json.load(sys.stdin); print(eval('d' + sys.argv[1]))" "$1"; }
step() { printf '\n== %s\n' "$1"; }
fail() { echo "FAILED: $1" >&2; exit 1; }

step "Sign up and log in as $EMAIL"
curl -sf -X POST "$BASE/api/auth/signup" -H 'Content-Type: application/json' \
  -d "{\"email\":\"$EMAIL\",\"password\":\"$PASSWORD\",\"name\":\"E2E Tester\"}" > /dev/null
TOKEN=$(curl -sf -X POST "$BASE/api/auth/login" -H 'Content-Type: application/json' \
  -d "{\"email\":\"$EMAIL\",\"password\":\"$PASSWORD\"}" | json "['accessToken']")
AUTH=(-H "Authorization: Bearer $TOKEN")

step "Pick an in-stock product"
PRODUCT=$(curl -sf "$BASE/api/products/search?category=books&size=1")
PID=$(echo "$PRODUCT" | json "['content'][0]['id']")
STOCK_BEFORE=$(echo "$PRODUCT" | json "['content'][0]['stockQuantity']")
echo "product $PID, stock $STOCK_BEFORE"

ADDRESS='{"shippingAddress":{"name":"E2E Tester","line1":"12 MG Road","city":"Bengaluru","state":"Karnataka","postalCode":"560001","phone":"9876543210"}}'

checkout() {
  curl -sf -X POST "$BASE/api/cart/items" "${AUTH[@]}" -H 'Content-Type: application/json' \
    -d "{\"productId\":$PID,\"quantity\":2}" > /dev/null
  curl -sf -X POST "$BASE/api/orders/checkout" "${AUTH[@]}" -H 'Content-Type: application/json' -d "$ADDRESS"
}

stock() { curl -sf "$BASE/api/products/$PID" | json "['stockQuantity']"; }

wait_for_status() {
  for _ in $(seq 1 20); do
    STATUS=$(curl -sf "$BASE/api/orders/$1" "${AUTH[@]}" | json "['status']")
    [ "$STATUS" = "$2" ] && return 0
    sleep 1
  done
  fail "order $1 is $STATUS, expected $2"
}

step "Checkout #1 (will be paid)"
ORDER=$(checkout)
OID=$(echo "$ORDER" | json "['id']")
LINK=$(echo "$ORDER" | json "['paymentLink']")
echo "order $OID $(echo "$ORDER" | json "['status']") total $(echo "$ORDER" | json "['totalAmount']")"
[ "$(stock)" -eq $((STOCK_BEFORE - 2)) ] || fail "stock was not reserved"
echo "stock reserved: $(stock)"

step "Pay through the mock gateway"
curl -sf -X POST "$LINK?outcome=success" > /dev/null
wait_for_status "$OID" PAID
echo "order $OID is PAID"

step "Checkout #2 (payment fails)"
ORDER2=$(checkout)
OID2=$(echo "$ORDER2" | json "['id']")
curl -sf -X POST "$(echo "$ORDER2" | json "['paymentLink']")?outcome=failure" > /dev/null
wait_for_status "$OID2" PAYMENT_FAILED
for _ in $(seq 1 20); do [ "$(stock)" -eq $((STOCK_BEFORE - 2)) ] && break; sleep 1; done
[ "$(stock)" -eq $((STOCK_BEFORE - 2)) ] || fail "stock was not released after failed payment"
echo "order $OID2 is PAYMENT_FAILED and its stock was released: $(stock)"

step "Emails sent to $EMAIL"
sleep 3
curl -sf "$MAILPIT/api/v1/search?query=to:$EMAIL" | python3 -c \
  "import sys,json; [print(' -', m['Subject']) for m in sorted(json.load(sys.stdin)['messages'], key=lambda m: m['Created'])]"

echo; echo "E2E OK"
