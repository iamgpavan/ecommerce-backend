-- Adds 100,000 synthetic products to product_db for load testing.
-- Deterministic (derived from the row number), so every run gets the same data.
-- Usage: docker compose exec -T mysql mysql -uroot -proot product_db < benchmarks/seed-products.sql
SET SESSION cte_max_recursion_depth = 200000;

INSERT INTO products (title, description, price, image_url, category_id, stock_quantity, created_at, updated_at)
WITH RECURSIVE seq (n) AS (
    SELECT 1 UNION ALL SELECT n + 1 FROM seq WHERE n < 100000
)
SELECT
    CONCAT(ELT(1 + (n % 10), 'Classic', 'Premium', 'Wireless', 'Compact', 'Smart', 'Eco', 'Pro', 'Ultra', 'Portable', 'Vintage'), ' ',
           ELT(1 + ((n DIV 10) % 12), 'Speaker', 'Notebook', 'Jacket', 'Lamp', 'Bottle', 'Backpack', 'Watch', 'Kettle',
               'Novel', 'Racket', 'Charger', 'Sneakers'), ' ',
           ELT(1 + ((n DIV 120) % 8), 'Alpha', 'Nova', 'Zen', 'Orbit', 'Pulse', 'Terra', 'Vega', 'Atlas'), ' #', n),
    CONCAT('Synthetic product ', n, ' generated for benchmarking. ',
           ELT(1 + (n % 5), 'Durable build and great value.', 'Loved by customers for everyday use.',
               'Lightweight and easy to carry.', 'Energy efficient design.', 'Limited edition release.')),
    ROUND(99 + ((n * 7919) % 50000) + 0.99, 2),
    CONCAT('https://picsum.photos/seed/p', n, '/400'),
    (SELECT id FROM categories ORDER BY id LIMIT 1 OFFSET 0) + (n % 5),
    50 + (n % 200),
    NOW(6), NOW(6)
FROM seq;
