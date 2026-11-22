-- Apply once to an existing ResQLink database before deploying US-15 to US-18.
-- Adds browser-local participant keys and persistent notification/message tables.

ALTER TABLE assistance_requests
    ADD COLUMN beneficiary_key VARCHAR(36) NULL;

ALTER TABLE volunteer_offers
    ADD COLUMN volunteer_key VARCHAR(36) NULL;

ALTER TABLE interventions
    ADD COLUMN beneficiary_key VARCHAR(36) NULL,
    ADD COLUMN volunteer_key VARCHAR(36) NULL;

CREATE TABLE user_notifications (
    id BINARY(16) NOT NULL,
    recipient_key VARCHAR(36) NOT NULL,
    recipient_role VARCHAR(20) NOT NULL,
    event_type VARCHAR(50) NOT NULL,
    title VARCHAR(150) NOT NULL,
    message VARCHAR(500) NOT NULL,
    request_id BINARY(16) NULL,
    intervention_id BINARY(16) NULL,
    created_at DATETIME(6) NOT NULL,
    is_read BOOLEAN NOT NULL DEFAULT FALSE,
    PRIMARY KEY (id),
    KEY idx_notifications_recipient_created (recipient_key, created_at)
) ENGINE=InnoDB;

CREATE TABLE conversation_messages (
    id BINARY(16) NOT NULL,
    intervention_id BINARY(16) NOT NULL,
    sender_key VARCHAR(36) NOT NULL,
    sender_role VARCHAR(20) NOT NULL,
    recipient_key VARCHAR(36) NOT NULL,
    body VARCHAR(2000) NOT NULL,
    sent_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    KEY idx_messages_conversation_sent (intervention_id, sent_at)
) ENGINE=InnoDB;
