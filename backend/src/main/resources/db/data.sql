-- Initial seed data (idempotent with MERGE / INSERT IGNORE style for H2 & MySQL)
-- Default passwords for all seeded accounts: admin123 (BCrypt encoded)

INSERT INTO sys_role (id, role_code, role_name, description, status)
SELECT 1, 'ADMIN', '超级管理员', '拥有系统全部功能权限与数据管理权限', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_role WHERE id = 1);

INSERT INTO sys_role (id, role_code, role_name, description, status)
SELECT 2, 'OPS_ENGINEER', '运维工程师', '负责资产维护、工单接单处理与状态流转', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_role WHERE id = 2);

INSERT INTO sys_role (id, role_code, role_name, description, status)
SELECT 3, 'EMPLOYEE', '普通员工', '可查看看板、提交工单与查看个人相关资产', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_role WHERE id = 3);

-- Menus & Permissions
INSERT INTO sys_menu (id, parent_id, menu_name, menu_type, path, component, perm_code, icon, sort_order)
SELECT 1, 0, '数据驾驶舱', 'MENU', '/dashboard', 'dashboard/index', 'dashboard:view', 'DataAnalysis', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE id = 1);

INSERT INTO sys_menu (id, parent_id, menu_name, menu_type, path, component, perm_code, icon, sort_order)
SELECT 2, 0, '工单中心', 'MENU', '/tickets', 'tickets/index', 'ticket:list', 'Tickets', 2
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE id = 2);

INSERT INTO sys_menu (id, parent_id, menu_name, menu_type, path, component, perm_code, icon, sort_order)
SELECT 3, 2, '创建工单', 'BUTTON', NULL, NULL, 'ticket:create', NULL, 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE id = 3);

INSERT INTO sys_menu (id, parent_id, menu_name, menu_type, path, component, perm_code, icon, sort_order)
SELECT 4, 2, '流转/处理工单', 'BUTTON', NULL, NULL, 'ticket:handle', NULL, 2
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE id = 4);

INSERT INTO sys_menu (id, parent_id, menu_name, menu_type, path, component, perm_code, icon, sort_order)
SELECT 5, 0, 'IT 资产管理', 'MENU', '/assets', 'assets/index', 'asset:list', 'Monitor', 3
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE id = 5);

INSERT INTO sys_menu (id, parent_id, menu_name, menu_type, path, component, perm_code, icon, sort_order)
SELECT 6, 5, '新增/编辑资产', 'BUTTON', NULL, NULL, 'asset:edit', NULL, 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE id = 6);

INSERT INTO sys_menu (id, parent_id, menu_name, menu_type, path, component, perm_code, icon, sort_order)
SELECT 7, 5, '删除资产', 'BUTTON', NULL, NULL, 'asset:delete', NULL, 2
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE id = 7);

INSERT INTO sys_menu (id, parent_id, menu_name, menu_type, path, component, perm_code, icon, sort_order)
SELECT 8, 0, '系统管理', 'DIR', '/system', NULL, 'system:dir', 'Setting', 4
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE id = 8);

INSERT INTO sys_menu (id, parent_id, menu_name, menu_type, path, component, perm_code, icon, sort_order)
SELECT 9, 8, '用户管理', 'MENU', '/system/users', 'system/users/index', 'sys:user:list', 'User', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE id = 9);

INSERT INTO sys_menu (id, parent_id, menu_name, menu_type, path, component, perm_code, icon, sort_order)
SELECT 10, 9, '编辑用户', 'BUTTON', NULL, NULL, 'sys:user:edit', NULL, 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE id = 10);

INSERT INTO sys_menu (id, parent_id, menu_name, menu_type, path, component, perm_code, icon, sort_order)
SELECT 11, 8, '角色权限', 'MENU', '/system/roles', 'system/roles/index', 'sys:role:list', 'UserFilled', 2
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE id = 11);

INSERT INTO sys_menu (id, parent_id, menu_name, menu_type, path, component, perm_code, icon, sort_order)
SELECT 12, 11, '编辑角色权限', 'BUTTON', NULL, NULL, 'sys:role:edit', NULL, 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE id = 12);

INSERT INTO sys_menu (id, parent_id, menu_name, menu_type, path, component, perm_code, icon, sort_order)
SELECT 13, 8, '审计日志', 'MENU', '/system/audit', 'system/audit/index', 'sys:audit:list', 'Document', 3
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE id = 13);

INSERT INTO sys_menu (id, parent_id, menu_name, menu_type, path, component, perm_code, icon, sort_order)
SELECT 14, 8, '部门架构', 'MENU', '/system/depts', 'system/depts/index', 'sys:dept:list', 'OfficeBuilding', 4
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE id = 14);

INSERT INTO sys_menu (id, parent_id, menu_name, menu_type, path, component, perm_code, icon, sort_order)
SELECT 15, 14, '编辑部门', 'BUTTON', NULL, NULL, 'sys:dept:edit', NULL, 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE id = 15);

INSERT INTO sys_menu (id, parent_id, menu_name, menu_type, path, component, perm_code, icon, sort_order)
SELECT 16, 8, '数据字典', 'MENU', '/system/dicts', 'system/dicts/index', 'sys:dict:list', 'Collection', 5
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE id = 16);

INSERT INTO sys_menu (id, parent_id, menu_name, menu_type, path, component, perm_code, icon, sort_order)
SELECT 17, 16, '编辑字典', 'BUTTON', NULL, NULL, 'sys:dict:edit', NULL, 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE id = 17);

INSERT INTO sys_menu (id, parent_id, menu_name, menu_type, path, component, perm_code, icon, sort_order)
SELECT 18, 8, '在线用户', 'MENU', '/system/online', 'system/online/index', 'sys:user:list', 'Connection', 6
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE id = 18);

INSERT INTO sys_menu (id, parent_id, menu_name, menu_type, path, component, perm_code, icon, sort_order)
SELECT 19, 0, '运维知识库', 'MENU', '/kb', 'kb/index', 'kb:list', 'Reading', 4
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE id = 19);

INSERT INTO sys_menu (id, parent_id, menu_name, menu_type, path, component, perm_code, icon, sort_order)
SELECT 20, 19, '编辑知识库', 'BUTTON', NULL, NULL, 'kb:edit', NULL, 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE id = 20);

-- 菜单与按钮权限
INSERT INTO sys_menu (id, parent_id, menu_name, menu_type, path, component, perm_code, icon, sort_order)
SELECT 21, 0, '运维公告', 'MENU', '/announcements', 'announcements/index', 'notice:list', 'Bell', 5
    WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE id = 21);

INSERT INTO sys_menu (id, parent_id, menu_name, menu_type, path, component, perm_code, icon, sort_order)
SELECT 22, 21, '发布/编辑公告', 'BUTTON', NULL, NULL, 'notice:edit', NULL, 1
    WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE id = 22);

-- 运维值班菜单与按钮权限
INSERT INTO sys_menu (id, parent_id, menu_name, menu_type, path, component, perm_code, icon, sort_order)
SELECT 23, 0, '运维值班', 'MENU', '/oncall', 'oncall/index', 'oncall:list', 'Calendar', 6
    WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE id = 23);
INSERT INTO sys_menu (id, parent_id, menu_name, menu_type, path, component, perm_code, icon, sort_order)
SELECT 24, 23, '管理排班', 'BUTTON', NULL, NULL, 'oncall:edit', NULL, 1
    WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE id = 24);

-- 设备巡检菜单与按钮权限
INSERT INTO sys_menu (id, parent_id, menu_name, menu_type, path, component, perm_code, icon, sort_order)
SELECT 25, 0, '设备巡检', 'MENU', '/inspections', 'inspections/index', 'inspect:list', 'Checked', 7
    WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE id = 25);
INSERT INTO sys_menu (id, parent_id, menu_name, menu_type, path, component, perm_code, icon, sort_order)
SELECT 26, 25, '提交巡检', 'BUTTON', NULL, NULL, 'inspect:edit', NULL, 1
    WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE id = 26);

-- 证书监控菜单与按钮权限
INSERT INTO sys_menu (id, parent_id, menu_name, menu_type, path, component, perm_code, icon, sort_order)
SELECT 27, 0, '证书监控', 'MENU', '/certs', 'certs/index', 'cert:list', 'Key', 8
    WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE id = 27);
INSERT INTO sys_menu (id, parent_id, menu_name, menu_type, path, component, perm_code, icon, sort_order)
SELECT 28, 27, '管理证书', 'BUTTON', NULL, NULL, 'cert:edit', NULL, 1
    WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE id = 28);

-- 运维中心目录（将 运维知识库/运维公告/运维值班 归入同一折叠目录）
INSERT INTO sys_menu (id, parent_id, menu_name, menu_type, path, component, perm_code, icon, sort_order)
SELECT 29, 0, '运维中心', 'DIR', '/ops', NULL, 'ops:dir', 'Operation', 5
    WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE id = 29);

-- 发布审批菜单与按钮权限（挂在 运维中心 id=29 下）
INSERT INTO sys_menu (id, parent_id, menu_name, menu_type, path, component, perm_code, icon, sort_order)
SELECT 30, 29, '发布审批', 'MENU', '/releases', 'releases/index', 'release:list', 'Promotion', 4
    WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE id = 30);
INSERT INTO sys_menu (id, parent_id, menu_name, menu_type, path, component, perm_code, icon, sort_order)
SELECT 31, 30, '提交发布', 'BUTTON', NULL, NULL, 'release:create', NULL, 1
    WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE id = 31);
INSERT INTO sys_menu (id, parent_id, menu_name, menu_type, path, component, perm_code, icon, sort_order)
SELECT 32, 30, '审批发布', 'BUTTON', NULL, NULL, 'release:approve', NULL, 2
    WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE id = 32);

UPDATE sys_menu SET parent_id = 29, sort_order = 1 WHERE id = 19;
UPDATE sys_menu SET parent_id = 29, sort_order = 2 WHERE id = 21;
UPDATE sys_menu SET parent_id = 29, sort_order = 3 WHERE id = 23;

-- 证书监控菜单与按钮权限
INSERT INTO sys_menu (id, parent_id, menu_name, menu_type, path, component, perm_code, icon, sort_order)
SELECT 27, 0, '证书监控', 'MENU', '/certs', 'certs/index', 'cert:list', 'Key', 8
    WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE id = 27);

INSERT INTO sys_menu (id, parent_id, menu_name, menu_type, path, component, perm_code, icon, sort_order)
SELECT 28, 27, '管理证书', 'BUTTON', NULL, NULL, 'cert:edit', NULL, 1
    WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE id = 28);

-- ==================== 服务健康拨测菜单与权限 ====================
INSERT INTO sys_menu (id, parent_id, menu_name, menu_type, path, icon, perm_code, sort_order)
SELECT 33, 29, '服务拨测', 'MENU', '/probes', 'Connection', 'probe:list', 5
    WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE id = 33);
INSERT INTO sys_menu (id, parent_id, menu_name, menu_type, path, icon, perm_code, sort_order)
SELECT 34, 33, '拨测管理', 'BUTTON', NULL, NULL, 'probe:manage', 1
    WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE id = 34);

-- ==================== 系统运行监控菜单（挂在 系统管理 id=8 下） ====================
INSERT INTO sys_menu (id, parent_id, menu_name, menu_type, path, component, perm_code, icon, sort_order)
SELECT 35, 8, '运行监控', 'MENU', '/system/monitor', 'system/monitor/index', 'sys:monitor:view', 'Monitor', 7
    WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE id = 35);


-- Role-Menu bindings
-- ADMIN gets all 1..13
INSERT INTO sys_role_menu (id, role_id, menu_id) SELECT 1, 1, 1 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 1);
INSERT INTO sys_role_menu (id, role_id, menu_id) SELECT 2, 1, 2 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 2);
INSERT INTO sys_role_menu (id, role_id, menu_id) SELECT 3, 1, 3 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 3);
INSERT INTO sys_role_menu (id, role_id, menu_id) SELECT 4, 1, 4 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 4);
INSERT INTO sys_role_menu (id, role_id, menu_id) SELECT 5, 1, 5 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 5);
INSERT INTO sys_role_menu (id, role_id, menu_id) SELECT 6, 1, 6 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 6);
INSERT INTO sys_role_menu (id, role_id, menu_id) SELECT 7, 1, 7 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 7);
INSERT INTO sys_role_menu (id, role_id, menu_id) SELECT 8, 1, 8 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 8);
INSERT INTO sys_role_menu (id, role_id, menu_id) SELECT 9, 1, 9 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 9);
INSERT INTO sys_role_menu (id, role_id, menu_id) SELECT 10, 1, 10 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 10);
INSERT INTO sys_role_menu (id, role_id, menu_id) SELECT 11, 1, 11 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 11);
INSERT INTO sys_role_menu (id, role_id, menu_id) SELECT 12, 1, 12 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 12);
INSERT INTO sys_role_menu (id, role_id, menu_id) SELECT 13, 1, 13 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 13);

-- OPS_ENGINEER gets dashboard, tickets(all), assets(list+edit), audit
INSERT INTO sys_role_menu (id, role_id, menu_id) SELECT 14, 2, 1 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 14);
INSERT INTO sys_role_menu (id, role_id, menu_id) SELECT 15, 2, 2 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 15);
INSERT INTO sys_role_menu (id, role_id, menu_id) SELECT 16, 2, 3 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 16);
INSERT INTO sys_role_menu (id, role_id, menu_id) SELECT 17, 2, 4 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 17);
INSERT INTO sys_role_menu (id, role_id, menu_id) SELECT 18, 2, 5 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 18);
INSERT INTO sys_role_menu (id, role_id, menu_id) SELECT 19, 2, 6 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 19);
INSERT INTO sys_role_menu (id, role_id, menu_id) SELECT 20, 2, 8 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 20);
INSERT INTO sys_role_menu (id, role_id, menu_id) SELECT 21, 2, 13 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 21);

-- EMPLOYEE gets dashboard, tickets(list+create), assets(list)
INSERT INTO sys_role_menu (id, role_id, menu_id) SELECT 22, 3, 1 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 22);
INSERT INTO sys_role_menu (id, role_id, menu_id) SELECT 23, 3, 2 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 23);
INSERT INTO sys_role_menu (id, role_id, menu_id) SELECT 24, 3, 3 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 24);
INSERT INTO sys_role_menu (id, role_id, menu_id) SELECT 25, 3, 5 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 25);

-- ADMIN bindings for v1.1 menus (depts & dicts)
INSERT INTO sys_role_menu (id, role_id, menu_id) SELECT 26, 1, 14 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 26);
INSERT INTO sys_role_menu (id, role_id, menu_id) SELECT 27, 1, 15 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 27);
INSERT INTO sys_role_menu (id, role_id, menu_id) SELECT 28, 1, 16 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 28);
INSERT INTO sys_role_menu (id, role_id, menu_id) SELECT 29, 1, 17 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 29);
INSERT INTO sys_role_menu (id, role_id, menu_id) SELECT 30, 1, 18 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 30);

-- Knowledge Base permissions: ADMIN & OPS can read+edit, EMPLOYEE can read
INSERT INTO sys_role_menu (id, role_id, menu_id) SELECT 31, 1, 19 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 31);
INSERT INTO sys_role_menu (id, role_id, menu_id) SELECT 32, 1, 20 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 32);
INSERT INTO sys_role_menu (id, role_id, menu_id) SELECT 33, 2, 19 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 33);
INSERT INTO sys_role_menu (id, role_id, menu_id) SELECT 34, 2, 20 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 34);
INSERT INTO sys_role_menu (id, role_id, menu_id) SELECT 35, 3, 19 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 35);

-- 角色授权：ADMIN(1) 和 OPS_ENGINEER(2) 可看+可编辑，EMPLOYEE(3) 仅可看
INSERT INTO sys_role_menu (id, role_id, menu_id) SELECT 36, 1, 21 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 36);
INSERT INTO sys_role_menu (id, role_id, menu_id) SELECT 37, 1, 22 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 37);
INSERT INTO sys_role_menu (id, role_id, menu_id) SELECT 38, 2, 21 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 38);
INSERT INTO sys_role_menu (id, role_id, menu_id) SELECT 39, 2, 22 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 39);
INSERT INTO sys_role_menu (id, role_id, menu_id) SELECT 40, 3, 21 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 40);

-- 角色授权：ADMIN(1) 和 OPS_ENGINEER(2) 可看+可排班，EMPLOYEE(3) 仅可查看
INSERT INTO sys_role_menu (id, role_id, menu_id) SELECT 41, 1, 23 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 41);
INSERT INTO sys_role_menu (id, role_id, menu_id) SELECT 42, 1, 24 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 42);
INSERT INTO sys_role_menu (id, role_id, menu_id) SELECT 43, 2, 23 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 43);
INSERT INTO sys_role_menu (id, role_id, menu_id) SELECT 44, 2, 24 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 44);
INSERT INTO sys_role_menu (id, role_id, menu_id) SELECT 45, 3, 23 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 45);

-- 角色授权：ADMIN(1) 和 OPS_ENGINEER(2) 可看+可提交，EMPLOYEE(3) 仅可查看
INSERT INTO sys_role_menu (id, role_id, menu_id) SELECT 46, 1, 25 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 46);
INSERT INTO sys_role_menu (id, role_id, menu_id) SELECT 47, 1, 26 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 47);
INSERT INTO sys_role_menu (id, role_id, menu_id) SELECT 48, 2, 25 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 48);
INSERT INTO sys_role_menu (id, role_id, menu_id) SELECT 49, 2, 26 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 49);
INSERT INTO sys_role_menu (id, role_id, menu_id) SELECT 50, 3, 25 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 50);

-- 角色授权：ADMIN(1) 和 OPS_ENGINEER(2) 可看+可提交，EMPLOYEE(3) 仅可查看
INSERT INTO sys_role_menu (id, role_id, menu_id) SELECT 51, 1, 27 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 51);
INSERT INTO sys_role_menu (id, role_id, menu_id) SELECT 52, 1, 28 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 52);
INSERT INTO sys_role_menu (id, role_id, menu_id) SELECT 53, 2, 27 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 53);
INSERT INTO sys_role_menu (id, role_id, menu_id) SELECT 54, 2, 28 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 54);
INSERT INTO sys_role_menu (id, role_id, menu_id) SELECT 55, 3, 27 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 55);

-- 运维中心目录授权给全部三个角色
INSERT INTO sys_role_menu (id, role_id, menu_id) SELECT 56, 1, 29 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 56);
INSERT INTO sys_role_menu (id, role_id, menu_id) SELECT 57, 2, 29 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 57);
INSERT INTO sys_role_menu (id, role_id, menu_id) SELECT 58, 3, 29 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 58);

-- 角色授权：ADMIN(1) 全权限；OPS_ENGINEER(2) 与 EMPLOYEE(3) 仅看+提交，不可审批（职责分离）
INSERT INTO sys_role_menu (id, role_id, menu_id) SELECT 59, 1, 30 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 59);
INSERT INTO sys_role_menu (id, role_id, menu_id) SELECT 60, 1, 31 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 60);
INSERT INTO sys_role_menu (id, role_id, menu_id) SELECT 61, 1, 32 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 61);
INSERT INTO sys_role_menu (id, role_id, menu_id) SELECT 62, 2, 30 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 62);
INSERT INTO sys_role_menu (id, role_id, menu_id) SELECT 63, 2, 31 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 63);
INSERT INTO sys_role_menu (id, role_id, menu_id) SELECT 64, 3, 30 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 64);
INSERT INTO sys_role_menu (id, role_id, menu_id) SELECT 65, 3, 31 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 65);

-- ADMIN(1)、OPS_ENGINEER(2) 可查看+管理；EMPLOYEE(3) 仅可查看
INSERT INTO sys_role_menu (id, role_id, menu_id) SELECT 66, 1, 33 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 66);
INSERT INTO sys_role_menu (id, role_id, menu_id) SELECT 67, 1, 34 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 67);
INSERT INTO sys_role_menu (id, role_id, menu_id) SELECT 68, 2, 33 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 68);
INSERT INTO sys_role_menu (id, role_id, menu_id) SELECT 69, 2, 34 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 69);
INSERT INTO sys_role_menu (id, role_id, menu_id) SELECT 70, 3, 33 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 70);

-- 系统运行监控：ADMIN(1) 和 OPS_ENGINEER(2) 可查看
INSERT INTO sys_role_menu (id, role_id, menu_id) SELECT 71, 1, 35 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 71);
INSERT INTO sys_role_menu (id, role_id, menu_id) SELECT 72, 2, 35 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 72);

-- 初始化 3 条拨测演示数据
INSERT INTO ops_service_probe (id, service_name, env, target_url, timeout_ms, enabled, last_status)
SELECT 1, 'NexOps API 文档服务', 'PROD', 'http://127.0.0.1:8080/v3/api-docs', 3000, 1, 'UNKNOWN'
    WHERE NOT EXISTS (SELECT 1 FROM ops_service_probe WHERE id = 1);
INSERT INTO ops_service_probe (id, service_name, env, target_url, timeout_ms, enabled, last_status)
SELECT 2, 'NexOps 登录页探活', 'STAGING', 'http://127.0.0.1:8080/swagger-ui/index.html', 3000, 1, 'UNKNOWN'
    WHERE NOT EXISTS (SELECT 1 FROM ops_service_probe WHERE id = 2);
INSERT INTO ops_service_probe (id, service_name, env, target_url, timeout_ms, enabled, last_status)
SELECT 3, '模拟异常支付网关', 'PROD', 'http://127.0.0.1:19999/health', 1500, 1, 'UNKNOWN'
    WHERE NOT EXISTS (SELECT 1 FROM ops_service_probe WHERE id = 3);