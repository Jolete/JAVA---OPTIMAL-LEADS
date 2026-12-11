CREATE TABLE leads (
    id VARCHAR(36) NOT NULL PRIMARY KEY,
    name VARCHAR(200) NOT NULL,
    stage VARCHAR(32) NOT NULL,
    conversation_id VARCHAR(36),
    version BIGINT NOT NULL
);

CREATE TABLE lead_notes (
    lead_id VARCHAR(36) NOT NULL,
    note_order INTEGER NOT NULL,
    note VARCHAR(4000) NOT NULL,
    PRIMARY KEY (lead_id, note_order),
    CONSTRAINT fk_lead_notes FOREIGN KEY (lead_id) REFERENCES leads (id)
);
