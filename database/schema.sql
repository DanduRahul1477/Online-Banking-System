-- =====================================================================
-- Online Banking System - MySQL Database Schema
-- =====================================================================

CREATE DATABASE IF NOT EXISTS online_banking_db
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

USE online_banking_db;

-- 1. Users Table (stores authentication & personal details for Customers and Admins)
CREATE TABLE IF NOT EXISTS users (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    full_name VARCHAR(100) NOT NULL,
    email VARCHAR(120) NOT NULL UNIQUE,
    password VARCHAR(255) NOT NULL,
    phone VARCHAR(20) NOT NULL,
    address VARCHAR(255),
    date_of_birth DATE,
    role VARCHAR(20) NOT NULL DEFAULT 'CUSTOMER',
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_users_email (email),
    INDEX idx_users_role (role)
) ENGINE=InnoDB;

-- 2. Admins Table (stores admin-specific metadata linked 1:1 to users)
CREATE TABLE IF NOT EXISTS admins (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL UNIQUE,
    employee_code VARCHAR(30) NOT NULL UNIQUE,
    department VARCHAR(80) NOT NULL DEFAULT 'Operations',
    designation VARCHAR(80) NOT NULL DEFAULT 'Bank Administrator',
    access_level VARCHAR(30) NOT NULL DEFAULT 'SUPER_ADMIN',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_admins_user FOREIGN KEY (user_id)
        REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB;

-- 3. Accounts Table (stores bank accounts belonging to customers)
CREATE TABLE IF NOT EXISTS accounts (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    account_number VARCHAR(20) NOT NULL UNIQUE,
    account_type VARCHAR(20) NOT NULL DEFAULT 'SAVINGS',
    balance DECIMAL(15, 2) NOT NULL DEFAULT 0.00,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    ifsc_code VARCHAR(20) NOT NULL DEFAULT 'OBS0001001',
    branch_name VARCHAR(100) NOT NULL DEFAULT 'Main Digital Branch',
    user_id BIGINT NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_accounts_user FOREIGN KEY (user_id)
        REFERENCES users(id) ON DELETE CASCADE,
    INDEX idx_accounts_number (account_number),
    INDEX idx_accounts_user (user_id)
) ENGINE=InnoDB;

-- 4. Transactions Table (stores immutable ledger entries for deposits, withdrawals, transfers)
CREATE TABLE IF NOT EXISTS transactions (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    transaction_reference VARCHAR(40) NOT NULL UNIQUE,
    account_id BIGINT NOT NULL,
    target_account_id BIGINT NULL,
    transaction_type VARCHAR(20) NOT NULL,
    amount DECIMAL(15, 2) NOT NULL,
    balance_after DECIMAL(15, 2) NOT NULL,
    description VARCHAR(255),
    status VARCHAR(20) NOT NULL DEFAULT 'SUCCESS',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_transactions_account FOREIGN KEY (account_id)
        REFERENCES accounts(id) ON DELETE CASCADE,
    CONSTRAINT fk_transactions_target_account FOREIGN KEY (target_account_id)
        REFERENCES accounts(id) ON DELETE SET NULL,
    INDEX idx_transactions_account (account_id),
    INDEX idx_transactions_type (transaction_type),
    INDEX idx_transactions_created_at (created_at)
) ENGINE=InnoDB;

-- 5. Beneficiaries Table (stores saved transfer recipients for customers)
CREATE TABLE IF NOT EXISTS beneficiaries (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    beneficiary_name VARCHAR(100) NOT NULL,
    account_number VARCHAR(20) NOT NULL,
    bank_name VARCHAR(100) NOT NULL DEFAULT 'Online Banking System',
    ifsc_code VARCHAR(20) NOT NULL DEFAULT 'OBS0001001',
    nickname VARCHAR(50),
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_beneficiaries_user FOREIGN KEY (user_id)
        REFERENCES users(id) ON DELETE CASCADE,
    UNIQUE KEY uk_user_beneficiary_account (user_id, account_number)
) ENGINE=InnoDB;
