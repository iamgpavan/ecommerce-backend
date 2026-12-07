CREATE TABLE categories (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    name        VARCHAR(100) NOT NULL,
    description VARCHAR(500),
    created_at  TIMESTAMP(6) NULL,
    updated_at  TIMESTAMP(6) NULL,
    CONSTRAINT uk_categories_name UNIQUE (name)
) ENGINE = InnoDB;

CREATE TABLE products (
    id             BIGINT AUTO_INCREMENT PRIMARY KEY,
    title          VARCHAR(255)   NOT NULL,
    description    VARCHAR(2000),
    price          DECIMAL(12, 2) NOT NULL,
    image_url      VARCHAR(1000),
    category_id    BIGINT         NOT NULL,
    stock_quantity INT            NOT NULL DEFAULT 0,
    version        BIGINT         NOT NULL DEFAULT 0,
    created_at     TIMESTAMP(6) NULL,
    updated_at     TIMESTAMP(6) NULL,
    CONSTRAINT fk_products_category FOREIGN KEY (category_id) REFERENCES categories (id),
    CONSTRAINT ck_products_stock CHECK (stock_quantity >= 0)
) ENGINE = InnoDB;
