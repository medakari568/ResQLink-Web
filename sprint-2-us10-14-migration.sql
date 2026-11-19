-- Apply once to the existing ResQLink MySQL database.
-- Existing requests and interventions are preserved.

ALTER TABLE assistance_requests
    MODIFY COLUMN status
        ENUM('ASSIGNED', 'CANCELLED', 'COMPLETED', 'IN_PROGRESS', 'OPEN')
        NOT NULL,
    ADD COLUMN association_id BINARY(16) NULL,
    ADD COLUMN association_name VARCHAR(150) NULL,
    ADD COLUMN deleted BOOLEAN NOT NULL DEFAULT FALSE;

ALTER TABLE interventions
    ADD COLUMN association_id BINARY(16) NULL,
    ADD COLUMN beneficiary_confirmed BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN rating INT NULL,
    ADD COLUMN rating_comment VARCHAR(1000) NULL,
    ADD COLUMN confirmed_at DATETIME(6) NULL;
