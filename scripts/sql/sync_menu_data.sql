-- 同步 sys_menu 与前端实际路由（基于 router/index.js）
-- 执行方式：mysql -h127.0.0.1 -ucqcnihao -pcqcnihao cqc_db < scripts/sql/sync_menu_data.sql
-- 说明：menu_type 1=目录 2=菜单页面；visible/status 均为 1；menu_code 唯一键

-- 1. 修正已有菜单路径（历史数据为 /system/*，实际前端为 /auth/*）
UPDATE sys_menu SET path='/auth/user' WHERE id=2;
UPDATE sys_menu SET path='/auth/role' WHERE id=3;
UPDATE sys_menu SET path='/auth/perm' WHERE id=4;
UPDATE sys_menu SET path='/auth/menu' WHERE id=5;
UPDATE sys_menu SET path='/quartz/job' WHERE id=57;

-- 2. 补齐缺失的顶级目录
INSERT INTO sys_menu (parent_id, menu_name, menu_code, path, component, icon, menu_type, sort, visible, status, perms)
VALUES
  (0, '业务管理', 'business', '/business', '', 'Goods', 1, 20, 1, 1, NULL),
  (0, '流程引擎', 'flow', '/flow', '', 'Share', 1, 30, 1, 1, NULL)
ON DUPLICATE KEY UPDATE menu_name=VALUES(menu_name), path=VALUES(path), icon=VALUES(icon), sort=VALUES(sort);

-- 3. 系统管理补充缺失的菜单页面（部门、登录日志、字典）
INSERT INTO sys_menu (parent_id, menu_name, menu_code, path, component, icon, menu_type, sort, visible, status, perms)
VALUES
  (1, '部门管理',   'auth-dept',      '/auth/dept',      'auth/DeptList',      'OfficeBuilding', 2, 50, 1, 1, 'auth:dept:list'),
  (1, '登录日志',   'auth-loginlog',  '/auth/loginlog',  'auth/LoginLog',      'DocumentChecked',2, 60, 1, 1, 'auth:loginlog:list'),
  (1, '字典管理',   'auth-dict',      '/auth/dict',      'auth/DictList',      'Collection',     2, 70, 1, 1, 'auth:dict:list')
ON DUPLICATE KEY UPDATE path=VALUES(path), component=VALUES(component), icon=VALUES(icon), perms=VALUES(perms), sort=VALUES(sort);

-- 4. 业务管理下的菜单页面
INSERT INTO sys_menu (parent_id, menu_name, menu_code, path, component, icon, menu_type, sort, visible, status, perms)
SELECT id, '产品管理', 'business-product', '/product', 'ProductList', 'Goods', 2, 10, 1, 1, 'business:product:view' FROM sys_menu WHERE menu_code='business'
ON DUPLICATE KEY UPDATE path=VALUES(path), component=VALUES(component), icon=VALUES(icon), perms=VALUES(perms), sort=VALUES(sort);

INSERT INTO sys_menu (parent_id, menu_name, menu_code, path, component, icon, menu_type, sort, visible, status, perms)
SELECT id, '订单管理', 'business-order', '/order', 'OrderList', 'Tickets', 2, 20, 1, 1, 'business:order:view' FROM sys_menu WHERE menu_code='business'
ON DUPLICATE KEY UPDATE path=VALUES(path), component=VALUES(component), icon=VALUES(icon), perms=VALUES(perms), sort=VALUES(sort);

INSERT INTO sys_menu (parent_id, menu_name, menu_code, path, component, icon, menu_type, sort, visible, status, perms)
SELECT id, '发票管理', 'business-invoice', '/invoice', 'InvoiceList', 'Document', 2, 30, 1, 1, 'business:invoice:view' FROM sys_menu WHERE menu_code='business'
ON DUPLICATE KEY UPDATE path=VALUES(path), component=VALUES(component), icon=VALUES(icon), perms=VALUES(perms), sort=VALUES(sort);

-- 5. 流程引擎下的菜单页面（对齐 router/index.js 中 flow/* 路由）
INSERT INTO sys_menu (parent_id, menu_name, menu_code, path, component, icon, menu_type, sort, visible, status, perms)
SELECT id, '流程定义', 'flow-definition', '/flow/definition', 'flow/DefinitionList', 'Share', 2, 10, 1, 1, 'flow:definition:list' FROM sys_menu WHERE menu_code='flow'
ON DUPLICATE KEY UPDATE path=VALUES(path), component=VALUES(component), icon=VALUES(icon), perms=VALUES(perms), sort=VALUES(sort);

INSERT INTO sys_menu (parent_id, menu_name, menu_code, path, component, icon, menu_type, sort, visible, status, perms)
SELECT id, '流程实例', 'flow-instance', '/flow/instance', 'flow/InstanceList', 'Connection', 2, 20, 1, 1, 'flow:instance:list' FROM sys_menu WHERE menu_code='flow'
ON DUPLICATE KEY UPDATE path=VALUES(path), component=VALUES(component), icon=VALUES(icon), perms=VALUES(perms), sort=VALUES(sort);

INSERT INTO sys_menu (parent_id, menu_name, menu_code, path, component, icon, menu_type, sort, visible, status, perms)
SELECT id, '待办任务', 'flow-task', '/flow/task', 'flow/TaskList', 'List', 2, 30, 1, 1, 'flow:task:pending' FROM sys_menu WHERE menu_code='flow'
ON DUPLICATE KEY UPDATE path=VALUES(path), component=VALUES(component), icon=VALUES(icon), perms=VALUES(perms), sort=VALUES(sort);

INSERT INTO sys_menu (parent_id, menu_name, menu_code, path, component, icon, menu_type, sort, visible, status, perms)
SELECT id, '流程分类', 'flow-category', '/flow/category', 'flow/CategoryList', 'Folder', 2, 40, 1, 1, 'flow:definition:list' FROM sys_menu WHERE menu_code='flow'
ON DUPLICATE KEY UPDATE path=VALUES(path), component=VALUES(component), icon=VALUES(icon), perms=VALUES(perms), sort=VALUES(sort);

INSERT INTO sys_menu (parent_id, menu_name, menu_code, path, component, icon, menu_type, sort, visible, status, perms)
SELECT id, '审批模板', 'flow-template', '/flow/template', 'flow/TemplateList', 'Document', 2, 50, 1, 1, 'flow:template:list' FROM sys_menu WHERE menu_code='flow'
ON DUPLICATE KEY UPDATE path=VALUES(path), component=VALUES(component), icon=VALUES(icon), perms=VALUES(perms), sort=VALUES(sort);

INSERT INTO sys_menu (parent_id, menu_name, menu_code, path, component, icon, menu_type, sort, visible, status, perms)
SELECT id, '表单定义', 'flow-form', '/flow/form', 'flow/FormList', 'EditPen', 2, 60, 1, 1, 'flow:definition:list' FROM sys_menu WHERE menu_code='flow'
ON DUPLICATE KEY UPDATE path=VALUES(path), component=VALUES(component), icon=VALUES(icon), perms=VALUES(perms), sort=VALUES(sort);

INSERT INTO sys_menu (parent_id, menu_name, menu_code, path, component, icon, menu_type, sort, visible, status, perms)
SELECT id, '候选组', 'flow-group', '/flow/group', 'flow/GroupList', 'UserFilled', 2, 70, 1, 1, 'flow:candidate-group:list' FROM sys_menu WHERE menu_code='flow'
ON DUPLICATE KEY UPDATE path=VALUES(path), component=VALUES(component), icon=VALUES(icon), perms=VALUES(perms), sort=VALUES(sort);

INSERT INTO sys_menu (parent_id, menu_name, menu_code, path, component, icon, menu_type, sort, visible, status, perms)
SELECT id, '操作日志', 'flow-log', '/flow/log', 'flow/FlowLog', 'DocumentChecked', 2, 80, 1, 1, 'flow:log:list' FROM sys_menu WHERE menu_code='flow'
ON DUPLICATE KEY UPDATE path=VALUES(path), component=VALUES(component), icon=VALUES(icon), perms=VALUES(perms), sort=VALUES(sort);

INSERT INTO sys_menu (parent_id, menu_name, menu_code, path, component, icon, menu_type, sort, visible, status, perms)
SELECT id, '流程统计', 'flow-statistics', '/flow/statistics', 'flow/StatisticsDashboard', 'DataAnalysis', 2, 90, 1, 1, 'flow:statistics:dashboard' FROM sys_menu WHERE menu_code='flow'
ON DUPLICATE KEY UPDATE path=VALUES(path), component=VALUES(component), icon=VALUES(icon), perms=VALUES(perms), sort=VALUES(sort);

INSERT INTO sys_menu (parent_id, menu_name, menu_code, path, component, icon, menu_type, sort, visible, status, perms)
SELECT id, '版本管理', 'flow-version', '/flow/version', 'flow/VersionList', 'Clock', 2, 100, 1, 1, 'flow:definition:list' FROM sys_menu WHERE menu_code='flow'
ON DUPLICATE KEY UPDATE path=VALUES(path), component=VALUES(component), icon=VALUES(icon), perms=VALUES(perms), sort=VALUES(sort);

INSERT INTO sys_menu (parent_id, menu_name, menu_code, path, component, icon, menu_type, sort, visible, status, perms)
SELECT id, '通知中心', 'flow-notification', '/flow/notification', 'flow/NotificationList', 'Bell', 2, 110, 1, 1, 'flow:notification:manage' FROM sys_menu WHERE menu_code='flow'
ON DUPLICATE KEY UPDATE path=VALUES(path), component=VALUES(component), icon=VALUES(icon), perms=VALUES(perms), sort=VALUES(sort);

INSERT INTO sys_menu (parent_id, menu_name, menu_code, path, component, icon, menu_type, sort, visible, status, perms)
SELECT id, 'Webhook', 'flow-webhook', '/flow/webhook', 'flow/WebhookList', 'Link', 2, 120, 1, 1, 'flow:webhook:list' FROM sys_menu WHERE menu_code='flow'
ON DUPLICATE KEY UPDATE path=VALUES(path), component=VALUES(component), icon=VALUES(icon), perms=VALUES(perms), sort=VALUES(sort);

INSERT INTO sys_menu (parent_id, menu_name, menu_code, path, component, icon, menu_type, sort, visible, status, perms)
SELECT id, 'SLA 时限', 'flow-sla', '/flow/sla', 'flow/SlaConfigList', 'Timer', 2, 130, 1, 1, 'flow:sla:list' FROM sys_menu WHERE menu_code='flow'
ON DUPLICATE KEY UPDATE path=VALUES(path), component=VALUES(component), icon=VALUES(icon), perms=VALUES(perms), sort=VALUES(sort);

INSERT INTO sys_menu (parent_id, menu_name, menu_code, path, component, icon, menu_type, sort, visible, status, perms)
SELECT id, '任务升级', 'flow-escalation', '/flow/escalation', 'flow/EscalationList', 'TopRight', 2, 140, 1, 1, 'flow:escalation:list' FROM sys_menu WHERE menu_code='flow'
ON DUPLICATE KEY UPDATE path=VALUES(path), component=VALUES(component), icon=VALUES(icon), perms=VALUES(perms), sort=VALUES(sort);

INSERT INTO sys_menu (parent_id, menu_name, menu_code, path, component, icon, menu_type, sort, visible, status, perms)
SELECT id, '迁移归档', 'flow-migration', '/flow/migration', 'flow/MigrationCenter', 'Switch', 2, 150, 1, 1, 'flow:migration:list' FROM sys_menu WHERE menu_code='flow'
ON DUPLICATE KEY UPDATE path=VALUES(path), component=VALUES(component), icon=VALUES(icon), perms=VALUES(perms), sort=VALUES(sort);

INSERT INTO sys_menu (parent_id, menu_name, menu_code, path, component, icon, menu_type, sort, visible, status, perms)
SELECT id, '流程角色', 'flow-user-role', '/flow/user-role', 'flow/UserRoleManage', 'Avatar', 2, 160, 1, 1, 'flow:role:list' FROM sys_menu WHERE menu_code='flow'
ON DUPLICATE KEY UPDATE path=VALUES(path), component=VALUES(component), icon=VALUES(icon), perms=VALUES(perms), sort=VALUES(sort);

INSERT INTO sys_menu (parent_id, menu_name, menu_code, path, component, icon, menu_type, sort, visible, status, perms)
SELECT id, '流程收藏', 'flow-favorite', '/flow/favorite', 'flow/FavoriteList', 'Star', 2, 170, 1, 1, 'flow:definition:list' FROM sys_menu WHERE menu_code='flow'
ON DUPLICATE KEY UPDATE path=VALUES(path), component=VALUES(component), icon=VALUES(icon), perms=VALUES(perms), sort=VALUES(sort);

INSERT INTO sys_menu (parent_id, menu_name, menu_code, path, component, icon, menu_type, sort, visible, status, perms)
SELECT id, '一致性巡检', 'flow-consistency', '/flow/consistency', 'flow/ConsistencyCheck', 'CircleCheck', 2, 180, 1, 1, 'flow:consistency:check' FROM sys_menu WHERE menu_code='flow'
ON DUPLICATE KEY UPDATE path=VALUES(path), component=VALUES(component), icon=VALUES(icon), perms=VALUES(perms), sort=VALUES(sort);

INSERT INTO sys_menu (parent_id, menu_name, menu_code, path, component, icon, menu_type, sort, visible, status, perms)
SELECT id, '流程操作历史', 'flow-operation-history', '/flow/operation-history', 'flow/OperationHistory', 'Clock', 2, 190, 1, 1, 'flow:log:list' FROM sys_menu WHERE menu_code='flow'
ON DUPLICATE KEY UPDATE path=VALUES(path), component=VALUES(component), icon=VALUES(icon), perms=VALUES(perms), sort=VALUES(sort);

INSERT INTO sys_menu (parent_id, menu_name, menu_code, path, component, icon, menu_type, sort, visible, status, perms)
SELECT id, '流程建模', 'flow-modeler', '/flow/modeler', 'flow/BpmnModeler', 'MagicStick', 2, 200, 1, 1, 'flow:definition:list' FROM sys_menu WHERE menu_code='flow'
ON DUPLICATE KEY UPDATE path=VALUES(path), component=VALUES(component), icon=VALUES(icon), perms=VALUES(perms), sort=VALUES(sort);

INSERT INTO sys_menu (parent_id, menu_name, menu_code, path, component, icon, menu_type, sort, visible, status, perms)
SELECT id, '作业管理', 'flow-jobs', '/flow/jobs', 'flow/Jobs', 'Timer', 2, 210, 1, 1, 'flow:instance:list' FROM sys_menu WHERE menu_code='flow'
ON DUPLICATE KEY UPDATE path=VALUES(path), component=VALUES(component), icon=VALUES(icon), perms=VALUES(perms), sort=VALUES(sort);

-- 6. 调度中心补充缺失的执行日志
INSERT INTO sys_menu (parent_id, menu_name, menu_code, path, component, icon, menu_type, sort, visible, status, perms)
SELECT id, '执行日志', 'quartz-log', '/quartz/log', 'quartz/ExecutionLog', 'DocumentChecked', 2, 20, 1, 1, 'quartz:job:list' FROM sys_menu WHERE menu_code='quartz'
ON DUPLICATE KEY UPDATE path=VALUES(path), component=VALUES(component), icon=VALUES(icon), perms=VALUES(perms), sort=VALUES(sort);

-- 5b. 业务菜单下的按钮权限项（对齐定时任务 57 下的按钮结构）
INSERT IGNORE INTO sys_menu (parent_id, menu_name, menu_code, path, component, icon, menu_type, sort, visible, status, perms) VALUES
(70,'产品查看','business-product-view',NULL,NULL,NULL,3,1,1,1,'business:product:view'),
(70,'产品新增','business-product-create',NULL,NULL,NULL,3,2,1,1,'business:product:create'),
(70,'产品修改','business-product-update',NULL,NULL,NULL,3,3,1,1,'business:product:update'),
(70,'产品删除','business-product-delete',NULL,NULL,NULL,3,4,1,1,'business:product:delete'),
(71,'订单查看','business-order-view',NULL,NULL,NULL,3,1,1,1,'business:order:view'),
(71,'订单新增','business-order-create',NULL,NULL,NULL,3,2,1,1,'business:order:create'),
(71,'订单修改','business-order-update',NULL,NULL,NULL,3,3,1,1,'business:order:update'),
(71,'订单删除','business-order-delete',NULL,NULL,NULL,3,4,1,1,'business:order:delete'),
(72,'发票查看','business-invoice-view',NULL,NULL,NULL,3,1,1,1,'business:invoice:view'),
(72,'发票新增','business-invoice-create',NULL,NULL,NULL,3,2,1,1,'business:invoice:create'),
(72,'发票修改','business-invoice-update',NULL,NULL,NULL,3,3,1,1,'business:invoice:update'),
(72,'发票删除','business-invoice-delete',NULL,NULL,NULL,3,4,1,1,'business:invoice:delete');

-- 6b. 执行日志页面的批量删除按钮权限
INSERT IGNORE INTO sys_menu (parent_id, menu_name, menu_code, path, component, icon, menu_type, sort, visible, status, perms)
SELECT id, '删除日志', 'quartz-log-delete', NULL, NULL, NULL, 3, 10, 1, 1, 'quartz:job:delete'
FROM sys_menu WHERE menu_code='quartz-log'
ON DUPLICATE KEY UPDATE perms=VALUES(perms), sort=VALUES(sort);

-- 7. 角色菜单授权（角色码为小写，admin 拥有全部菜单）
DELETE FROM sys_role_menu WHERE role_code='ADMIN'; -- 清理历史错误大写授权
INSERT IGNORE INTO sys_role_menu (role_code, menu_id) SELECT 'admin', id FROM sys_menu;
INSERT IGNORE INTO sys_role_menu (role_code, menu_id) SELECT 'flow_admin', id FROM sys_menu WHERE menu_code IN ('flow','flow-definition','flow-instance','flow-task','flow-category','flow-template','flow-form','flow-group','flow-log','flow-statistics','flow-version','flow-notification','flow-webhook','flow-sla','flow-escalation','flow-migration','flow-user-role','flow-favorite','flow-consistency','flow-operation-history','flow-modeler','flow-jobs');
INSERT IGNORE INTO sys_role_menu (role_code, menu_id) SELECT 'flow_designer', id FROM sys_menu WHERE menu_code IN ('flow','flow-definition','flow-template','flow-form','flow-modeler','flow-version','flow-category');
INSERT IGNORE INTO sys_role_menu (role_code, menu_id) SELECT 'flow_auditor', id FROM sys_menu WHERE menu_code IN ('flow','flow-task','flow-instance','flow-favorite','flow-operation-history');
INSERT IGNORE INTO sys_role_menu (role_code, menu_id) SELECT 'flow_user', id FROM sys_menu WHERE menu_code IN ('flow','flow-task','flow-instance','flow-favorite');
INSERT IGNORE INTO sys_role_menu (role_code, menu_id) SELECT 'flow_viewer', id FROM sys_menu WHERE menu_code IN ('flow','flow-instance','flow-statistics','flow-log');
INSERT IGNORE INTO sys_role_menu (role_code, menu_id) SELECT 'viewer', id FROM sys_menu WHERE menu_type IN (1,2) AND menu_code NOT LIKE 'flow%';
INSERT IGNORE INTO sys_role_menu (role_code, menu_id) SELECT 'user', id FROM sys_menu WHERE menu_code IN ('business','business-product','business-order','business-invoice');
