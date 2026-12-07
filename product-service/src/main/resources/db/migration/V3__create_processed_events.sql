CREATE TABLE processed_events (
    event_id     VARCHAR(36)  PRIMARY KEY,
    processed_at TIMESTAMP(6) NOT NULL
) ENGINE = InnoDB;
