INSERT INTO categories (name, description, created_at, updated_at) VALUES
    ('electronics', 'Phones, laptops and accessories', NOW(6), NOW(6)),
    ('books', 'Printed and digital books', NOW(6), NOW(6)),
    ('fashion', 'Clothing, footwear and accessories', NOW(6), NOW(6)),
    ('home', 'Home and kitchen essentials', NOW(6), NOW(6)),
    ('sports', 'Sports and fitness equipment', NOW(6), NOW(6));

INSERT INTO products (title, description, price, image_url, category_id, stock_quantity, created_at, updated_at)
SELECT p.title, p.description, p.price, p.image_url, c.id, p.stock, NOW(6), NOW(6)
FROM (
    SELECT 'Wireless Bluetooth Headphones' AS title, 'Over-ear, active noise cancellation, 30h battery' AS description, 2999.00 AS price, 'https://picsum.photos/seed/headphones/400' AS image_url, 'electronics' AS category, 50 AS stock
    UNION ALL SELECT 'USB-C Fast Charger 65W', 'GaN charger for laptops and phones', 1499.00, 'https://picsum.photos/seed/charger/400', 'electronics', 120
    UNION ALL SELECT 'Mechanical Keyboard', 'Hot-swappable switches, RGB backlight', 4599.00, 'https://picsum.photos/seed/keyboard/400', 'electronics', 35
    UNION ALL SELECT '27-inch 4K Monitor', 'IPS panel, HDR10, USB-C power delivery', 24999.00, 'https://picsum.photos/seed/monitor/400', 'electronics', 15
    UNION ALL SELECT 'Clean Code', 'A Handbook of Agile Software Craftsmanship by Robert C. Martin', 599.00, 'https://picsum.photos/seed/cleancode/400', 'books', 80
    UNION ALL SELECT 'Designing Data-Intensive Applications', 'Martin Kleppmann on reliable, scalable systems', 1299.00, 'https://picsum.photos/seed/ddia/400', 'books', 60
    UNION ALL SELECT 'Head First Design Patterns', 'A brain-friendly guide to design patterns', 899.00, 'https://picsum.photos/seed/hfdp/400', 'books', 45
    UNION ALL SELECT 'Cotton Crew-neck T-Shirt', '100% cotton, regular fit', 499.00, 'https://picsum.photos/seed/tshirt/400', 'fashion', 200
    UNION ALL SELECT 'Running Shoes', 'Lightweight mesh upper, cushioned sole', 3499.00, 'https://picsum.photos/seed/shoes/400', 'fashion', 70
    UNION ALL SELECT 'Denim Jacket', 'Classic fit, stonewash finish', 2199.00, 'https://picsum.photos/seed/jacket/400', 'fashion', 40
    UNION ALL SELECT 'Non-stick Cookware Set', '5-piece set, induction compatible', 3999.00, 'https://picsum.photos/seed/cookware/400', 'home', 25
    UNION ALL SELECT 'Stainless Steel Water Bottle', 'Insulated, 1 litre', 699.00, 'https://picsum.photos/seed/bottle/400', 'home', 150
    UNION ALL SELECT 'LED Desk Lamp', 'Adjustable colour temperature, USB powered', 1199.00, 'https://picsum.photos/seed/lamp/400', 'home', 90
    UNION ALL SELECT 'Yoga Mat', '6mm, anti-slip, with carry strap', 899.00, 'https://picsum.photos/seed/yogamat/400', 'sports', 110
    UNION ALL SELECT 'Adjustable Dumbbells 20kg', 'Pair, quick-lock plates', 4999.00, 'https://picsum.photos/seed/dumbbells/400', 'sports', 20
    UNION ALL SELECT 'Cricket Bat - English Willow', 'Grade 2 English willow, full size', 7999.00, 'https://picsum.photos/seed/cricketbat/400', 'sports', 12
) p
JOIN categories c ON c.name = p.category;
