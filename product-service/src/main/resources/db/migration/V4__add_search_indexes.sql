-- Text search: LIKE '%term%' cannot use a B-tree index and scanned every row.
-- A FULLTEXT index lets MATCH ... AGAINST look terms up in an inverted index instead.
ALTER TABLE products ADD FULLTEXT INDEX ft_products_title_description (title, description);

-- Category + price-range filters: one composite index serves both predicates
-- (equality on category_id first, then the range on price).
CREATE INDEX idx_products_category_price ON products (category_id, price);
