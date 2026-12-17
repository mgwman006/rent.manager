CREATE TABLE IF NOT EXISTS rent_manager.support_requests
(
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    version     BIGINT       DEFAULT NULL,
    created_at  DATETIME(6)  DEFAULT NULL,
    updated_at  DATETIME(6)  DEFAULT NULL,
    name        VARCHAR(255) NOT NULL,
    email       VARCHAR(255) DEFAULT NULL,
    subject     VARCHAR(255) NOT NULL,
    message     VARCHAR(4000) NOT NULL,
    phone_number VARCHAR(255) NOT NULL,
    status      VARCHAR(20)  NOT NULL DEFAULT 'OPEN',
    reference   VARCHAR(40)  NOT NULL,
    assigned_to BIGINT       DEFAULT NULL,
    closed_by   BIGINT       DEFAULT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_support_requests_reference UNIQUE (reference),
    INDEX idx_support_requests_status (status),
    INDEX idx_support_requests_assigned_to (assigned_to)
) ENGINE = InnoDB;
