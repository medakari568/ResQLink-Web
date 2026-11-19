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
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    PRIMARY KEY (id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS volunteer_offers (
    id BINARY(16) NOT NULL,
    offered_at DATETIME(6) NULL,
    volunteer_name VARCHAR(255) NULL,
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
    beneficiary_confirmed BOOLEAN NOT NULL DEFAULT FALSE,
    rating INT NULL,
    rating_comment VARCHAR(1000) NULL,
    confirmed_at DATETIME(6) NULL,
    PRIMARY KEY (id)
) ENGINE=InnoDB;
