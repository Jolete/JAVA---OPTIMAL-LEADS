CREATE TABLE outbox_events (
    id VARCHAR(36) NOT NULL PRIMARY KEY,
    aggregate_id VARCHAR(64) NOT NULL,
    body VARCHAR NOT NULL,
    created_at TIMESTAMP NOT NULL,
    published_at TIMESTAMP
);

CREATE INDEX ix_outbox_pending ON outbox_events (published_at, created_at);
