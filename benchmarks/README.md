# Product-service performance benchmarks

These benchmarks measure the read path of `product-service`, the busiest service in a store:
every product page and every search goes through it. They compare the service before and after
three optimisations.

| # | Optimisation | Where |
|---|--------------|-------|
| 1 | Redis cache-aside for `GET /products/{id}` (`@Cacheable`, 10 min TTL, eviction after commit on update, delete and stock changes) | `SelfProductService`, `InventoryService`, `CacheConfig` |
| 2 | MySQL `FULLTEXT` index on `(title, description)`; search uses `MATCH ... AGAINST` in boolean mode instead of `LIKE '%term%'` | `V4__add_search_indexes.sql`, `ProductSpecifications`, `MySqlFunctionsContributor` |
| 3 | Composite index `(category_id, price)` for category and price-range filters, and a fetch join so a page of results loads its categories in the same query (removes the N+1 queries) | `V4__add_search_indexes.sql`, `ProductRepository` |

## Method

- **Data:** 100,017 products in 5 categories (`seed-products.sql` adds 100,000 deterministic rows).
- **Target:** `product-service` called directly on port 8082, bypassing the gateway, so only the
  service is measured. MySQL 8.4 and Redis 7.4 ran in Docker on the same machine.
- **Load:** ApacheBench, 10,000 requests per scenario with 20 concurrent keep-alive connections,
  after a 500-request warm-up.
- **Rounds:** 3 rounds, alternating baseline and optimised builds. For the baseline, the indexes
  were dropped and the jar built from the commit before the optimisation was started (no cache,
  `LIKE` search).
- **Machine:** Apple M4 (10 cores), 16 GB RAM, macOS, JDK 24 running Java 21 bytecode.
  It was a developer laptop with other work running, so the rounds vary. The table shows the
  median of the 3 rounds, with the range in brackets.

Run it yourself:

```bash
docker compose exec -T mysql mysql -uroot -proot product_db < benchmarks/seed-products.sql
benchmarks/run.sh optimised-r1     # writes benchmarks/results/optimised-r1-*.txt
```

## Results (median of 3 rounds)

| Scenario | Baseline req/s | Optimised req/s | Change | Baseline p95 | Optimised p95 |
|----------|---------------:|----------------:|-------:|-------------:|--------------:|
| `GET /products/50000` | 1,131 (659–1,760) | 2,965 (2,819–4,171) | **2.6× more** | 42 ms | 15 ms |
| `GET /products/search?q=speaker` | 70.7 (69.5–85.1) | 145.5 (131.5–164.5) | **2.1× more** | 471 ms | 228 ms |
| `GET /products/search?category=electronics&minPrice=1000&maxPrice=1500` | 457 (426–594) | 443 (378–452) | no measurable change | 85 ms | 98 ms |

![Benchmark chart](../docs/images/benchmark.svg)

### What the database does (EXPLAIN ANALYZE, single query)

| Query | Before | After |
|-------|--------|-------|
| Count of products matching "speaker" | table scan, 100,017 rows, **161 ms** | full-text index search, 8,339 rows, **10 ms** |
| Count of electronics priced 1,000–1,500 | table scan, 100,017 rows, **31 ms** | covering index lookup, 20,005 rows, **2.9 ms** |

## Reading the results

- **Product by id:** a cache hit costs one Redis `GET`. MySQL is not touched, so throughput went up
  2.6× and p95 latency dropped from 42 ms to 15 ms. Eviction runs after the transaction commits:
  evicting before the commit would let a concurrent read put the old stock level back in the cache.
- **Text search:** `LIKE '%speaker%'` cannot use a B-tree index, so every search read all 100,017
  rows. The FULLTEXT index answers from an inverted index (16× faster for the count query alone).
  End to end, the request is about 2× faster. The rest of the time goes on building the page in
  Java and serialising it to JSON.
- **Category and price filter:** the composite index makes the query itself about 10× cheaper, but
  this did not make the HTTP request faster. Even the baseline query was cheap (31 ms for the
  count and 2 ms for the 20-row page), so the request time is mostly spent in the application
  (connection pool, Hibernate, serialisation). The index will matter more as the catalogue grows,
  because the table scan grows with every row added. The next step for this endpoint would be to
  profile the application tier, not to add more indexes.
- **Limits of this test:** one hot product id is the best case for the cache (a popular product
  page). A real catalogue spreads reads over many ids, so the hit rate would be lower.
  The tests also ran on one laptop with the database alongside the service, not on separate
  servers.

Raw ApacheBench output for every round is in [`results/`](results/).
