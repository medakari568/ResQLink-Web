CREATE DATABASE IF NOT EXISTS resqlink_requests
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_0900_ai_ci;

USE resqlink_requests;

CREATE TABLE IF NOT EXISTS assistance_requests (
    id BINARY(16) NOT NULL,
    category ENUM('CLOTHING','GROCERIES','OTHER','TUTORING') NOT NULL,
    created_at DATETIME(6) NOT NULL,
    description VARCHAR(2000) NOT NULL,
    location VARCHAR(255) NOT NULL,
    preferred_date DATE NOT NULL,
    status ENUM('ASSIGNED','CANCELLED','COMPLETED','IN_PROGRESS','OPEN') NOT NULL,
    title VARCHAR(150) NOT NULL,
    association_id BINARY(16) NULL,
    association_name VARCHAR(150) NULL,
    beneficiary_key VARCHAR(36) NULL,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    PRIMARY KEY (id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS volunteer_offers (
    id BINARY(16) NOT NULL,
    offered_at DATETIME(6) NULL,
    volunteer_name VARCHAR(255) NULL,
    volunteer_key VARCHAR(36) NULL,
    request_id BINARY(16) NOT NULL,
    status ENUM('ACCEPTED','PENDING','REJECTED','WITHDRAWN') NOT NULL,
    PRIMARY KEY (id),
    KEY idx_volunteer_offers_request_id (request_id),
    CONSTRAINT fk_volunteer_offer_request
        FOREIGN KEY (request_id) REFERENCES assistance_requests (id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS interventions (
    id BINARY(16) NOT NULL,
    completed_at DATETIME(6) NULL,
    created_at DATETIME(6) NULL,
    offer_id BINARY(16) NOT NULL,
    request_id BINARY(16) NOT NULL,
    started_at DATETIME(6) NULL,
    status ENUM('COMPLETED','IN_PROGRESS','PENDING') NOT NULL,
    volunteer_name VARCHAR(255) NOT NULL,
    association_id BINARY(16) NULL,
    beneficiary_key VARCHAR(36) NULL,
    volunteer_key VARCHAR(36) NULL,
    beneficiary_confirmed BOOLEAN NOT NULL DEFAULT FALSE,
    rating INT NULL,
    rating_comment VARCHAR(1000) NULL,
    confirmed_at DATETIME(6) NULL,
    PRIMARY KEY (id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS user_notifications (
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

CREATE TABLE IF NOT EXISTS conversation_messages (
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
