-- Apply once to an existing ResQLink database before deploying US-19 to US-27 (auth-service).
-- Creates associations, users, password_reset_tokens, and moderation_reports tables.

CREATE TABLE IF NOT EXISTS associations (
    id BINARY(16) NOT NULL,
    name VARCHAR(150) NOT NULL,
    registration_number VARCHAR(100) NULL,
    description VARCHAR(1000) NULL,
    verification_status ENUM('PENDING','APPROVED','REJECTED') NOT NULL DEFAULT 'PENDING',
    verification_note VARCHAR(500) NULL,
    verified_by_user_id BINARY(16) NULL,
    verified_at DATETIME(6) NULL,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS users (
    id BINARY(16) NOT NULL,
    full_name VARCHAR(120) NOT NULL,
    email VARCHAR(180) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    phone VARCHAR(40) NULL,
    location VARCHAR(255) NULL,
    bio VARCHAR(1000) NULL,
    role ENUM('BENEFICIARY','VOLUNTEER','COORDINATOR','ADMIN') NOT NULL,
    account_status ENUM('ACTIVE','SUSPENDED','DELETED') NOT NULL DEFAULT 'ACTIVE',
    association_id BINARY(16) NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_users_email (email),
    CONSTRAINT fk_users_association
        FOREIGN KEY (association_id) REFERENCES associations (id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS password_reset_tokens (
    id BINARY(16) NOT NULL,
    token VARCHAR(120) NOT NULL,
    user_id BINARY(16) NOT NULL,
    expires_at DATETIME(6) NOT NULL,
    used BOOLEAN NOT NULL DEFAULT FALSE,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_password_reset_token (token),
    CONSTRAINT fk_password_reset_user
        FOREIGN KEY (user_id) REFERENCES users (id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS moderation_reports (
    id BINARY(16) NOT NULL,
    reporter_id BINARY(16) NOT NULL,
    reporter_name VARCHAR(120) NULL,
    target_type ENUM('REQUEST','USER') NOT NULL,
    target_id BINARY(16) NOT NULL,
    reason ENUM('SPAM','FRAUD','HARASSMENT','INAPPROPRIATE_CONTENT','FAKE_ACCOUNT','OTHER') NOT NULL,
    details VARCHAR(2000) NOT NULL,
    status ENUM('OPEN','UNDER_REVIEW','ACTION_TAKEN','DISMISSED') NOT NULL DEFAULT 'OPEN',
    action_taken ENUM('NONE','REQUEST_REMOVED','USER_SUSPENDED','WARNING_ISSUED') NOT NULL DEFAULT 'NONE',
    admin_note VARCHAR(1000) NULL,
    resolved_by_admin_id BINARY(16) NULL,
    created_at DATETIME(6) NOT NULL,
    resolved_at DATETIME(6) NULL,
    PRIMARY KEY (id),
    KEY idx_moderation_reports_reporter (reporter_id, created_at),
    KEY idx_moderation_reports_status (status, created_at)
) ENGINE=InnoDB;
