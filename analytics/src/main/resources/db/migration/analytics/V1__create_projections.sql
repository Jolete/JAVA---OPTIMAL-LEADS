CREATE TABLE conversation_projection (
    id VARCHAR(36) NOT NULL PRIMARY KEY,
    title VARCHAR(255) NOT NULL,
    message_count INTEGER NOT NULL,
    version BIGINT NOT NULL
);

CREATE TABLE lead_projection (
    id VARCHAR(36) NOT NULL PRIMARY KEY,
    name VARCHAR(200) NOT NULL,
    stage VARCHAR(32) NOT NULL,
    version BIGINT NOT NULL
);

CREATE TABLE processed_events (
    id VARCHAR(36) NOT NULL PRIMARY KEY
);
