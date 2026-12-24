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
    data_scope VARCHAR(20) NOT NULL DEFAULT 'ALL' COMMENT 'ALL, DEPT, SELF',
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
    version INT NOT NULL DEFAULT 0,
    deleted TINYINT NOT NULL DEFAULT 0,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS ops_asset_log (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    asset_id BIGINT NOT NULL,
    asset_code VARCHAR(50) NOT NULL,
    action_type VARCHAR(30) NOT NULL COMMENT 'PURCHASE, ASSIGN, RETURN, REPAIR, FINISH_REPAIR, SCRAP, TICKET_ASSIGN',
    from_status VARCHAR(20),
    to_status VARCHAR(20),
    from_owner VARCHAR(50),
    to_owner VARCHAR(50),
    operator_name VARCHAR(50) NOT NULL,
    ticket_no VARCHAR(50),
    remark VARCHAR(500),
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP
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
    overdue TINYINT NOT NULL DEFAULT 0,
    rating TINYINT,
    feedback VARCHAR(500),
    resolved_time DATETIME,
    closed_time DATETIME,
    deleted TINYINT NOT NULL DEFAULT 0,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS ops_ticket_attachment (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    ticket_id BIGINT NOT NULL,
    file_name VARCHAR(200) NOT NULL,
    stored_name VARCHAR(200) NOT NULL,
    content_type VARCHAR(100),
    file_size BIGINT NOT NULL DEFAULT 0,
    uploader_name VARCHAR(50) NOT NULL,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP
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

CREATE TABLE IF NOT EXISTS sys_dept (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    parent_id BIGINT NOT NULL DEFAULT 0,
    dept_name VARCHAR(60) NOT NULL,
    leader VARCHAR(50),
    phone VARCHAR(20),
    sort_order INT NOT NULL DEFAULT 0,
    status TINYINT NOT NULL DEFAULT 1,
    deleted TINYINT NOT NULL DEFAULT 0,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS sys_dict_type (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    dict_name VARCHAR(80) NOT NULL,
    dict_type VARCHAR(80) NOT NULL UNIQUE,
    status TINYINT NOT NULL DEFAULT 1,
    remark VARCHAR(200),
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS sys_dict_data (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    dict_type VARCHAR(80) NOT NULL,
    dict_label VARCHAR(80) NOT NULL,
    dict_value VARCHAR(80) NOT NULL,
    tag_type VARCHAR(20) DEFAULT 'info',
    sort_order INT NOT NULL DEFAULT 0,
    status TINYINT NOT NULL DEFAULT 1,
    remark VARCHAR(200),
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS sys_notice (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    title VARCHAR(150) NOT NULL,
    content VARCHAR(1000) NOT NULL,
    notice_type VARCHAR(30) NOT NULL DEFAULT 'TICKET',
    is_read TINYINT NOT NULL DEFAULT 0,
    related_ticket_id BIGINT,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS ops_kb_article (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    title VARCHAR(180) NOT NULL,
    category VARCHAR(40) NOT NULL DEFAULT 'INCIDENT',
    tags VARCHAR(200),
    content TEXT NOT NULL,
    author_id BIGINT NOT NULL,
    author_name VARCHAR(50) NOT NULL,
    source_ticket_id BIGINT,
    source_ticket_no VARCHAR(50),
    view_count INT NOT NULL DEFAULT 0,
    deleted TINYINT NOT NULL DEFAULT 0,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS sys_announcement (
                                                id BIGINT AUTO_INCREMENT PRIMARY KEY,
                                                title VARCHAR(150) NOT NULL,
    content VARCHAR(2000) NOT NULL,
    level VARCHAR(20) NOT NULL DEFAULT 'INFO' COMMENT 'INFO, WARNING, URGENT',
    pinned TINYINT NOT NULL DEFAULT 0 COMMENT '1=置顶, 0=普通',
    status TINYINT NOT NULL DEFAULT 1 COMMENT '1=已发布, 0=草稿',
    author_name VARCHAR(50) NOT NULL,
    deleted TINYINT NOT NULL DEFAULT 0,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP
    );

CREATE TABLE IF NOT EXISTS ops_oncall_schedule (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    duty_date DATE NOT NULL,
    shift_type VARCHAR(20) NOT NULL DEFAULT 'ALL_DAY' COMMENT 'DAY, NIGHT, ALL_DAY',
    primary_user_id BIGINT NOT NULL,
    primary_user_name VARCHAR(50),
    primary_phone VARCHAR(20),
    backup_user_id BIGINT,
    backup_user_name VARCHAR(50),
    remark VARCHAR(300),
    deleted TINYINT NOT NULL DEFAULT 0,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS ops_inspection(
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    asset_id BIGINT NOT NULL ,
    asset_code VARCHAR(50),
    asset_name VARCHAR(100),
    cpu_usage INT NOT NULL DEFAULT 0,
    mem_usage INT NOT NULL DEFAULT 0,
    disk_usage INT  NOT NULL DEFAULT 0,
    result VARCHAR(20) NOT NULL DEFAULT 'NORMAL'  COMMENT 'NORMAL, ABNORMAL',
    remark VARCHAR(500),
    inspector_name VARCHAR(50),
    ticket_no VARCHAR(50),
    inspect_time DATETIME DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS ops_ssl_cert(
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    domain VARCHAR(150) NOT NULL,
    issuer VARCHAR(100),
    expire_date DATE NOT NULL,
    owner_name VARCHAR(50),
    renew_count INT NOT NULL DEFAULT 0,
    last_renew_time DATETIME,
    remark VARCHAR(300),
    deleted TINYINT NOT NULL DEFAULT 0,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS ops_release(
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    release_no VARCHAR(50) NOT NULL,
    app_name VARCHAR(80) NOT NULL,
    version_tag VARCHAR(40) NOT NULL,
    env VARCHAR(20) NOT NULL DEFAULT 'PROD' COMMENT 'TEST,STAGING,PROD',
    change_summary 	VARCHAR(1000) NOT NULL,
    rollback_plan VARCHAR(500) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING,APPROVED,REJECTED,DEPLOYED,ROLLBACK',
    applicant_id BIGINT NOT NULL ,
    applicant_name VARCHAR(50),
    approver_name VARCHAR(50),
    approve_comment VARCHAR(500),
    approve_time DATETIME,
    deploy_time	DATETIME,
    create_time	DATETIME DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS ops_service_probe (
                                                 id BIGINT AUTO_INCREMENT PRIMARY KEY,
                                                 service_name VARCHAR(100) NOT NULL UNIQUE,
    env VARCHAR(20) NOT NULL DEFAULT 'PROD',
    target_url VARCHAR(300) NOT NULL,
    timeout_ms INT NOT NULL DEFAULT 3000,
    enabled INT NOT NULL DEFAULT 1,
    last_status VARCHAR(20) NOT NULL DEFAULT 'UNKNOWN',
    last_http_code INT,
    last_latency_ms BIGINT,
    last_error VARCHAR(300),
    last_check_time DATETIME,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP
);
