CREATE TABLE saga_events (
    id VARCHAR(36) NOT NULL PRIMARY KEY,
    event_name VARCHAR(100) NOT NULL,
    correlation_id VARCHAR(100) NOT NULL,
    status VARCHAR(50) NOT NULL,
    last_error VARCHAR(1000),
    version BIGINT NOT NULL
);
