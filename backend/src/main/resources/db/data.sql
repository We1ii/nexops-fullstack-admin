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
