CREATE TABLE carts (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id    BIGINT NOT NULL,
    created_at TIMESTAMP(6) NULL,
    updated_at TIMESTAMP(6) NULL,
    CONSTRAINT uk_carts_user UNIQUE (user_id)
) ENGINE = InnoDB;

CREATE TABLE cart_items (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    cart_id    BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    quantity   INT    NOT NULL,
    created_at TIMESTAMP(6) NULL,
    updated_at TIMESTAMP(6) NULL,
    CONSTRAINT uk_cart_items_product UNIQUE (cart_id, product_id),
    CONSTRAINT fk_cart_items_cart FOREIGN KEY (cart_id) REFERENCES carts (id) ON DELETE CASCADE
) ENGINE = InnoDB;

CREATE TABLE orders (
    id               BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id          BIGINT         NOT NULL,
    user_email       VARCHAR(255)   NOT NULL,
    status           VARCHAR(20)    NOT NULL,
    total_amount     DECIMAL(12, 2) NOT NULL,
    currency         CHAR(3)        NOT NULL,
    ship_name        VARCHAR(100)   NOT NULL,
    ship_line1       VARCHAR(255)   NOT NULL,
    ship_line2       VARCHAR(255),
    ship_city        VARCHAR(100)   NOT NULL,
    ship_state       VARCHAR(100)   NOT NULL,
    ship_postal_code VARCHAR(10)    NOT NULL,
    ship_phone       VARCHAR(20)    NOT NULL,
    payment_id       VARCHAR(100),
    payment_link     VARCHAR(1000),
    version          BIGINT         NOT NULL DEFAULT 0,
    created_at       TIMESTAMP(6) NULL,
    updated_at       TIMESTAMP(6) NULL,
    INDEX idx_orders_user_created (user_id, created_at),
    INDEX idx_orders_status_created (status, created_at)
) ENGINE = InnoDB;

CREATE TABLE order_items (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_id      BIGINT         NOT NULL,
    product_id    BIGINT         NOT NULL,
    product_title VARCHAR(255)   NOT NULL,
    unit_price    DECIMAL(12, 2) NOT NULL,
    quantity      INT            NOT NULL,
    created_at    TIMESTAMP(6) NULL,
    updated_at    TIMESTAMP(6) NULL,
    CONSTRAINT fk_order_items_order FOREIGN KEY (order_id) REFERENCES orders (id) ON DELETE CASCADE
) ENGINE = InnoDB;

CREATE TABLE outbox_events (
    id           VARCHAR(36)  PRIMARY KEY,
    topic        VARCHAR(100) NOT NULL,
    message_key  VARCHAR(100) NOT NULL,
    payload      TEXT         NOT NULL,
    created_at   TIMESTAMP(6) NOT NULL,
    published_at TIMESTAMP(6) NULL,
    attempts     INT          NOT NULL DEFAULT 0,
    INDEX idx_outbox_unpublished (published_at, created_at)
) ENGINE = InnoDB;
