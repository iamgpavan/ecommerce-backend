CREATE TABLE payments (
    id                BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_id          BIGINT         NOT NULL,
    user_id           BIGINT         NOT NULL,
    amount            DECIMAL(12, 2) NOT NULL,
    currency          VARCHAR(3)     NOT NULL,
    status            VARCHAR(20)    NOT NULL,
    gateway           VARCHAR(20)    NOT NULL,
    gateway_reference VARCHAR(100),
    payment_link      VARCHAR(1000),
    failure_reason    VARCHAR(255),
    version           BIGINT         NOT NULL DEFAULT 0,
    created_at        TIMESTAMP(6) NULL,
    updated_at        TIMESTAMP(6) NULL,
    CONSTRAINT uk_payments_order UNIQUE (order_id),
    CONSTRAINT uk_payments_reference UNIQUE (gateway_reference)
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
