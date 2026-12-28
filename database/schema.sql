-- =====================================================================
-- Rental Management System - MySQL 8+ Database Schema
-- Khop 100% voi src/common/model/*, src/common/enums/* va docs/protocol.md
-- =====================================================================

CREATE DATABASE IF NOT EXISTS rental_management
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

USE rental_management;

SET FOREIGN_KEY_CHECKS = 0;

DROP TABLE IF EXISTS notifications;
DROP TABLE IF EXISTS payments;
DROP TABLE IF EXISTS invoice_details;
DROP TABLE IF EXISTS invoices;
DROP TABLE IF EXISTS utility_readings;
DROP TABLE IF EXISTS utility_meters;
DROP TABLE IF EXISTS utility_rates;
DROP TABLE IF EXISTS contracts;
DROP TABLE IF EXISTS rooms;
DROP TABLE IF EXISTS users;
DROP TABLE IF EXISTS tenants;

SET FOREIGN_KEY_CHECKS = 1;

-- 1. Nguoi thue (F03)
CREATE TABLE tenants (
    tenant_id     BIGINT AUTO_INCREMENT PRIMARY KEY,
    full_name     VARCHAR(120) NOT NULL,
    national_id   VARCHAR(30)  NULL,
    phone         VARCHAR(20)  NOT NULL,
    email         VARCHAR(120) NULL,
    date_of_birth DATE         NULL,
    address       VARCHAR(255) NULL,
    status        ENUM('ACTIVE', 'INACTIVE') NOT NULL DEFAULT 'ACTIVE',
    created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_tenants_national_id (national_id),
    INDEX idx_tenants_status (status),
    INDEX idx_tenants_phone (phone)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 2. Tai khoan he thong (F01, F07)
-- DB-01: ADMIN -> tenant_id IS NULL; TENANT -> tenant_id IS NOT NULL
CREATE TABLE users (
    user_id       BIGINT AUTO_INCREMENT PRIMARY KEY,
    username      VARCHAR(60)  NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    role          ENUM('ADMIN', 'TENANT') NOT NULL,
    tenant_id     BIGINT       NULL,
    status        ENUM('ACTIVE', 'LOCKED', 'INACTIVE') NOT NULL DEFAULT 'ACTIVE',
    created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_users_username (username),
    UNIQUE KEY uk_users_tenant_id (tenant_id),
    CONSTRAINT fk_users_tenant
        FOREIGN KEY (tenant_id) REFERENCES tenants(tenant_id)
        ON DELETE RESTRICT,
    CONSTRAINT chk_users_role_tenant
        CHECK ((role = 'ADMIN' AND tenant_id IS NULL) OR (role = 'TENANT' AND tenant_id IS NOT NULL))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 3. Phong tro (F02)
CREATE TABLE rooms (
    room_id       BIGINT AUTO_INCREMENT PRIMARY KEY,
    room_code     VARCHAR(30)   NOT NULL,
    floor         INT           NULL,
    area_m2       DECIMAL(8,2)  NULL,
    base_rent     DECIMAL(12,2) NOT NULL,
    max_occupants INT           NOT NULL DEFAULT 1,
    status        ENUM('AVAILABLE', 'OCCUPIED', 'MAINTENANCE', 'INACTIVE') NOT NULL DEFAULT 'AVAILABLE',
    description   TEXT          NULL,
    created_at    DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_rooms_code (room_code),
    INDEX idx_rooms_status (status),
    CONSTRAINT chk_rooms_area CHECK (area_m2 IS NULL OR area_m2 > 0),
    CONSTRAINT chk_rooms_base_rent CHECK (base_rent >= 0),
    CONSTRAINT chk_rooms_max_occupants CHECK (max_occupants > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 4. Hop dong thue (F04)
-- DB-02: end_date >= start_date
-- DB-03: Khong cho phep 2 hop dong ACTIVE trung ngay tren cung room_id (kiem tra trong transaction tai ContractService)
CREATE TABLE contracts (
    contract_id     BIGINT AUTO_INCREMENT PRIMARY KEY,
    contract_code   VARCHAR(40)   NOT NULL,
    room_id         BIGINT        NOT NULL,
    tenant_id       BIGINT        NOT NULL,
    start_date      DATE          NOT NULL,
    end_date        DATE          NOT NULL,
    monthly_rent    DECIMAL(12,2) NOT NULL,
    deposit_amount  DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    payment_due_day INT           NOT NULL DEFAULT 5,
    status          ENUM('DRAFT', 'ACTIVE', 'ENDED', 'TERMINATED', 'CANCELLED') NOT NULL DEFAULT 'DRAFT',
    terms           TEXT          NULL,
    created_by      BIGINT        NULL,
    created_at      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_contracts_code (contract_code),
    INDEX idx_contracts_room_status_dates (room_id, status, start_date, end_date),
    INDEX idx_contracts_tenant_status (tenant_id, status),
    CONSTRAINT fk_contracts_room
        FOREIGN KEY (room_id) REFERENCES rooms(room_id)
        ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT fk_contracts_tenant
        FOREIGN KEY (tenant_id) REFERENCES tenants(tenant_id)
        ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT fk_contracts_created_by
        FOREIGN KEY (created_by) REFERENCES users(user_id)
        ON DELETE SET NULL ON UPDATE CASCADE,
    CONSTRAINT chk_contracts_dates CHECK (end_date >= start_date),
    CONSTRAINT chk_contracts_rent CHECK (monthly_rent >= 0),
    CONSTRAINT chk_contracts_deposit CHECK (deposit_amount >= 0),
    CONSTRAINT chk_contracts_due_day CHECK (payment_due_day BETWEEN 1 AND 28)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 5. Don gia dien nuoc
CREATE TABLE utility_rates (
    rate_id        BIGINT AUTO_INCREMENT PRIMARY KEY,
    utility_type   ENUM('ELECTRICITY', 'WATER') NOT NULL,
    unit           VARCHAR(20)   NOT NULL,
    price_per_unit DECIMAL(12,2) NOT NULL,
    effective_from DATE          NOT NULL,
    created_by     BIGINT        NULL,
    created_at     DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_utility_rates_type_date (utility_type, effective_from),
    CONSTRAINT fk_utility_rates_created_by
        FOREIGN KEY (created_by) REFERENCES users(user_id)
        ON DELETE SET NULL ON UPDATE CASCADE,
    CONSTRAINT chk_utility_rates_price CHECK (price_per_unit >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 6. Dong ho dien nuoc
CREATE TABLE utility_meters (
    meter_id     BIGINT AUTO_INCREMENT PRIMARY KEY,
    room_id      BIGINT      NOT NULL,
    utility_type ENUM('ELECTRICITY', 'WATER') NOT NULL,
    meter_number VARCHAR(50) NOT NULL,
    installed_at DATE        NOT NULL,
    removed_at   DATE        NULL,
    status       ENUM('ACTIVE', 'INACTIVE') NOT NULL DEFAULT 'ACTIVE',
    UNIQUE KEY uk_utility_meters_number (meter_number),
    INDEX idx_utility_meters_room (room_id),
    CONSTRAINT fk_utility_meters_room
        FOREIGN KEY (room_id) REFERENCES rooms(room_id)
        ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT chk_utility_meters_dates CHECK (removed_at IS NULL OR removed_at >= installed_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 7. Ghi chi so dien nuoc
-- DB-04: current_reading >= previous_reading
-- DB-05: UNIQUE(meter_id, billing_month), billing_month la ngay dau thang
CREATE TABLE utility_readings (
    reading_id       BIGINT AUTO_INCREMENT PRIMARY KEY,
    meter_id         BIGINT        NOT NULL,
    contract_id      BIGINT        NOT NULL,
    rate_id          BIGINT        NOT NULL,
    billing_month    DATE          NOT NULL,
    reading_date     DATE          NOT NULL,
    previous_reading DECIMAL(12,2) NOT NULL,
    current_reading  DECIMAL(12,2) NOT NULL,
    consumption      DECIMAL(12,2) NOT NULL,
    unit_price       DECIMAL(12,2) NOT NULL,
    amount           DECIMAL(14,2) NOT NULL,
    recorded_by      BIGINT        NULL,
    created_at       DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_readings_meter_month (meter_id, billing_month),
    INDEX idx_readings_contract_month (contract_id, billing_month),
    CONSTRAINT fk_readings_meter
        FOREIGN KEY (meter_id) REFERENCES utility_meters(meter_id)
        ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT fk_readings_contract
        FOREIGN KEY (contract_id) REFERENCES contracts(contract_id)
        ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT fk_readings_rate
        FOREIGN KEY (rate_id) REFERENCES utility_rates(rate_id)
        ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT fk_readings_recorded_by
        FOREIGN KEY (recorded_by) REFERENCES users(user_id)
        ON DELETE SET NULL ON UPDATE CASCADE,
    CONSTRAINT chk_readings_billing_month CHECK (DAY(billing_month) = 1),
    CONSTRAINT chk_readings_prev CHECK (previous_reading >= 0),
    CONSTRAINT chk_readings_monotonic CHECK (current_reading >= previous_reading),
    CONSTRAINT chk_readings_consumption CHECK (consumption >= 0),
    CONSTRAINT chk_readings_unit_price CHECK (unit_price >= 0),
    CONSTRAINT chk_readings_amount CHECK (amount >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 8. Hoa don (F05)
-- DB-06: UNIQUE(contract_id, billing_month)
CREATE TABLE invoices (
    invoice_id    BIGINT AUTO_INCREMENT PRIMARY KEY,
    invoice_code  VARCHAR(40)   NOT NULL,
    contract_id   BIGINT        NOT NULL,
    billing_month DATE          NOT NULL,
    issued_date   DATE          NULL,
    due_date      DATE          NOT NULL,
    total_amount  DECIMAL(14,2) NOT NULL,
    status        ENUM('DRAFT', 'ISSUED', 'PARTIALLY_PAID', 'PAID', 'CANCELLED') NOT NULL DEFAULT 'DRAFT',
    notes         TEXT          NULL,
    created_by    BIGINT        NULL,
    created_at    DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_invoices_code (invoice_code),
    UNIQUE KEY uk_invoices_contract_month (contract_id, billing_month),
    INDEX idx_invoices_status_due (status, due_date),
    CONSTRAINT fk_invoices_contract
        FOREIGN KEY (contract_id) REFERENCES contracts(contract_id)
        ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT fk_invoices_created_by
        FOREIGN KEY (created_by) REFERENCES users(user_id)
        ON DELETE SET NULL ON UPDATE CASCADE,
    CONSTRAINT chk_invoices_billing_month CHECK (DAY(billing_month) = 1),
    CONSTRAINT chk_invoices_due CHECK (issued_date IS NULL OR due_date >= issued_date),
    CONSTRAINT chk_invoices_total CHECK (total_amount >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 9. Chi tiet hoa don
CREATE TABLE invoice_details (
    invoice_detail_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    invoice_id        BIGINT        NOT NULL,
    item_type         ENUM('RENT', 'ELECTRICITY', 'WATER', 'SERVICE', 'OTHER') NOT NULL,
    description       VARCHAR(255)  NOT NULL,
    quantity          DECIMAL(12,2) NOT NULL,
    unit              VARCHAR(30)   NULL,
    unit_price        DECIMAL(12,2) NOT NULL,
    line_total        DECIMAL(14,2) NOT NULL,
    reading_id        BIGINT        NULL,
    created_at        DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_invoice_details_invoice (invoice_id),
    CONSTRAINT fk_invoice_details_invoice
        FOREIGN KEY (invoice_id) REFERENCES invoices(invoice_id)
        ON DELETE CASCADE ON UPDATE CASCADE,
    CONSTRAINT fk_invoice_details_reading
        FOREIGN KEY (reading_id) REFERENCES utility_readings(reading_id)
        ON DELETE SET NULL ON UPDATE CASCADE,
    CONSTRAINT chk_invoice_details_qty CHECK (quantity > 0),
    CONSTRAINT chk_invoice_details_price CHECK (unit_price >= 0),
    CONSTRAINT chk_invoice_details_total CHECK (line_total >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 10. Thanh toan (F06)
-- DB-09: 0 < amount <= remainingAmount (kiem tra trong transaction voi SELECT ... FOR UPDATE)
CREATE TABLE payments (
    payment_id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    payment_code          VARCHAR(40)   NOT NULL,
    invoice_id            BIGINT        NOT NULL,
    amount                DECIMAL(14,2) NOT NULL,
    payment_method        ENUM('CASH', 'BANK_TRANSFER', 'QR') NOT NULL,
    transaction_reference VARCHAR(100)  NULL,
    payment_date          DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    status                ENUM('COMPLETED', 'VOIDED') NOT NULL DEFAULT 'COMPLETED',
    received_by           BIGINT        NULL,
    note                  TEXT          NULL,
    UNIQUE KEY uk_payments_code (payment_code),
    INDEX idx_payments_invoice_status (invoice_id, status),
    CONSTRAINT fk_payments_invoice
        FOREIGN KEY (invoice_id) REFERENCES invoices(invoice_id)
        ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT fk_payments_received_by
        FOREIGN KEY (received_by) REFERENCES users(user_id)
        ON DELETE SET NULL ON UPDATE CASCADE,
    CONSTRAINT chk_payments_amount CHECK (amount > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 11. Thong bao
CREATE TABLE notifications (
    notification_id   BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id           BIGINT       NOT NULL,
    invoice_id        BIGINT       NULL,
    notification_type ENUM('INVOICE_ISSUED', 'PAYMENT_DUE', 'PAYMENT_OVERDUE', 'PAYMENT_RECEIVED', 'GENERAL') NOT NULL,
    title             VARCHAR(200) NOT NULL,
    content           TEXT         NOT NULL,
    scheduled_at      DATETIME     NULL,
    sent_at           DATETIME     NULL,
    read_at           DATETIME     NULL,
    status            ENUM('PENDING', 'SENT', 'FAILED', 'CANCELLED') NOT NULL DEFAULT 'SENT',
    created_at        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_notifications_user_created (user_id, created_at),
    CONSTRAINT fk_notifications_user
        FOREIGN KEY (user_id) REFERENCES users(user_id)
        ON DELETE CASCADE ON UPDATE CASCADE,
    CONSTRAINT fk_notifications_invoice
        FOREIGN KEY (invoice_id) REFERENCES invoices(invoice_id)
        ON DELETE SET NULL ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
