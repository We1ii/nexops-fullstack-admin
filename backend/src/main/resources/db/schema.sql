-- ============================================================
-- NexOps Enterprise Asset & Ticket Operations Platform Schema
-- Compatible with MySQL 8.0 and H2 (MODE=MySQL)
-- ============================================================

CREATE TABLE IF NOT EXISTS sys_user (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    username VARCHAR(50) NOT NULL UNIQUE,
    password VARCHAR(100) NOT NULL,
    nickname VARCHAR(50) NOT NULL,
    email VARCHAR(100),
    phone VARCHAR(20),
    department VARCHAR(60),
    avatar VARCHAR(255),
    status TINYINT NOT NULL DEFAULT 1 COMMENT '1=enabled, 0=disabled',
    deleted TINYINT NOT NULL DEFAULT 0,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS sys_role (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    role_code VARCHAR(50) NOT NULL UNIQUE,
    role_name VARCHAR(50) NOT NULL,
    description VARCHAR(200),
    status TINYINT NOT NULL DEFAULT 1,
    deleted TINYINT NOT NULL DEFAULT 0,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS sys_menu (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    parent_id BIGINT NOT NULL DEFAULT 0,
    menu_name VARCHAR(50) NOT NULL,
    menu_type VARCHAR(10) NOT NULL COMMENT 'DIR, MENU, BUTTON',
    path VARCHAR(120),
    component VARCHAR(120),
    perm_code VARCHAR(100),
    icon VARCHAR(50),
    sort_order INT NOT NULL DEFAULT 0,
    visible TINYINT NOT NULL DEFAULT 1,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS sys_user_role (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    role_id BIGINT NOT NULL
);

CREATE TABLE IF NOT EXISTS sys_role_menu (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    role_id BIGINT NOT NULL,
    menu_id BIGINT NOT NULL
);

CREATE TABLE IF NOT EXISTS ops_asset (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    asset_code VARCHAR(50) NOT NULL UNIQUE,
    asset_name VARCHAR(100) NOT NULL,
    category VARCHAR(40) NOT NULL COMMENT 'SERVER, LAPTOP, NETWORK, LICENSE, MONITOR',
    brand_model VARCHAR(100),
    serial_number VARCHAR(100),
    location VARCHAR(100),
    status VARCHAR(20) NOT NULL DEFAULT 'IDLE' COMMENT 'IDLE, IN_USE, MAINTENANCE, SCRAPPED',
    owner_id BIGINT,
    owner_name VARCHAR(50),
    department VARCHAR(60),
    purchase_date DATE,
    purchase_price DECIMAL(12, 2),
    remark VARCHAR(500),
    deleted TINYINT NOT NULL DEFAULT 0,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS ops_ticket (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    ticket_no VARCHAR(50) NOT NULL UNIQUE,
    title VARCHAR(150) NOT NULL,
    description VARCHAR(2000),
    category VARCHAR(40) NOT NULL COMMENT 'INCIDENT, CHANGE, ASSET_REQUEST, ACCESS',
    priority VARCHAR(20) NOT NULL DEFAULT 'MEDIUM' COMMENT 'LOW, MEDIUM, HIGH, URGENT',
    status VARCHAR(20) NOT NULL DEFAULT 'OPEN' COMMENT 'OPEN, IN_PROGRESS, RESOLVED, CLOSED, REJECTED',
    asset_id BIGINT,
    asset_code VARCHAR(50),
    requester_id BIGINT NOT NULL,
    requester_name VARCHAR(50),
    assignee_id BIGINT,
    assignee_name VARCHAR(50),
    resolution VARCHAR(1000),
    sla_hours INT NOT NULL DEFAULT 24,
    resolved_time DATETIME,
    closed_time DATETIME,
    deleted TINYINT NOT NULL DEFAULT 0,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS ops_ticket_comment (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    ticket_id BIGINT NOT NULL,
    author_id BIGINT NOT NULL,
    author_name VARCHAR(50) NOT NULL,
    action_type VARCHAR(30) NOT NULL COMMENT 'COMMENT, STATUS_CHANGE, ASSIGN',
    content VARCHAR(1000) NOT NULL,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS sys_audit_log (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    username VARCHAR(50),
    module VARCHAR(50) NOT NULL,
    action VARCHAR(80) NOT NULL,
    method VARCHAR(10),
    request_uri VARCHAR(200),
    request_params VARCHAR(1000),
    ip_address VARCHAR(64),
    status TINYINT NOT NULL DEFAULT 1 COMMENT '1=success, 0=fail',
    error_msg VARCHAR(500),
    cost_ms BIGINT DEFAULT 0,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP
);
