-- One MySQL server, one schema per service (database-per-service pattern).
-- Each service gets its own user that can only touch its own schema.
CREATE DATABASE IF NOT EXISTS user_db;
CREATE DATABASE IF NOT EXISTS product_db;
CREATE DATABASE IF NOT EXISTS order_db;
CREATE DATABASE IF NOT EXISTS payment_db;

CREATE USER IF NOT EXISTS 'user_svc'@'%'    IDENTIFIED BY 'user_svc_pwd';
CREATE USER IF NOT EXISTS 'product_svc'@'%' IDENTIFIED BY 'product_svc_pwd';
CREATE USER IF NOT EXISTS 'order_svc'@'%'   IDENTIFIED BY 'order_svc_pwd';
CREATE USER IF NOT EXISTS 'payment_svc'@'%' IDENTIFIED BY 'payment_svc_pwd';

GRANT ALL PRIVILEGES ON user_db.*    TO 'user_svc'@'%';
GRANT ALL PRIVILEGES ON product_db.* TO 'product_svc'@'%';
GRANT ALL PRIVILEGES ON order_db.*   TO 'order_svc'@'%';
GRANT ALL PRIVILEGES ON payment_db.* TO 'payment_svc'@'%';
FLUSH PRIVILEGES;
