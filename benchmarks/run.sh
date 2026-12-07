#!/usr/bin/env bash
# Load-tests product-service directly (bypassing the gateway, to measure the service itself).
# Usage: benchmarks/run.sh <label>      e.g. benchmarks/run.sh baseline
# Needs ApacheBench (ab). Raw output goes to benchmarks/results/<label>-<scenario>.txt
set -euo pipefail

LABEL=${1:?usage: run.sh <label>}
BASE=${PRODUCT_URL:-http://localhost:8082}
REQUESTS=${REQUESTS:-10000}
CONCURRENCY=${CONCURRENCY:-20}
OUT="$(dirname "$0")/results"
mkdir -p "$OUT"

declare -a NAMES=(product-by-id text-search category-price-filter)
declare -a URLS=(
  "$BASE/products/50000"
  "$BASE/products/search?q=speaker&size=20"
  "$BASE/products/search?category=electronics&minPrice=1000&maxPrice=1500&size=20"
)

printf '%-24s %10s %10s %10s %10s %10s\n' scenario req/s mean_ms p50_ms p95_ms p99_ms
for i in "${!NAMES[@]}"; do
  name=${NAMES[$i]}
  url=${URLS[$i]}
  ab -q -k -n 500 -c "$CONCURRENCY" "$url" > /dev/null 2>&1   # warm-up (JIT, connection pools)
  ab -q -k -n "$REQUESTS" -c "$CONCURRENCY" "$url" > "$OUT/$LABEL-$name.txt" 2>&1
  f="$OUT/$LABEL-$name.txt"
  rps=$(awk '/Requests per second/ {print $4}' "$f")
  mean=$(awk '/Time per request/ && /\(mean\)/ && !/across/ {print $4}' "$f")
  p50=$(awk '$1=="50%" {print $2}' "$f")
  p95=$(awk '$1=="95%" {print $2}' "$f")
  p99=$(awk '$1=="99%" {print $2}' "$f")
  failed=$(awk '/Failed requests/ {print $3}' "$f")
  non2xx=$(awk '/Non-2xx responses/ {print $3}' "$f")
  printf '%-24s %10s %10s %10s %10s %10s' "$name" "$rps" "$mean" "$p50" "$p95" "$p99"
  [ "${failed:-0}" != "0" ] || [ -n "${non2xx:-}" ] && printf '   (failed=%s non2xx=%s)' "${failed:-0}" "${non2xx:-0}"
  echo
done
