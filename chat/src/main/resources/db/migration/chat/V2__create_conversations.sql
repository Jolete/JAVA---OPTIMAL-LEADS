CREATE TABLE conversations (
    id VARCHAR(36) NOT NULL PRIMARY KEY,
    title VARCHAR(255) NOT NULL,
    summary VARCHAR(500),
    version BIGINT NOT NULL
);

CREATE TABLE conversation_messages (
    conversation_id VARCHAR(36) NOT NULL,
    message_order INTEGER NOT NULL,
    message VARCHAR(4000) NOT NULL,
    PRIMARY KEY (conversation_id, message_order),
    CONSTRAINT fk_conversation_messages FOREIGN KEY (conversation_id) REFERENCES conversations (id)
);
