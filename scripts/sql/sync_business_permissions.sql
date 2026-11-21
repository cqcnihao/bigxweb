-- =========================================================================
-- big-business 业务权限对齐脚本（2026-11-19）
--
-- 背景：sys_auth.sql 旧种子数据使用 business:order:list / business:product:create 等
--       编码，与 Controller 实际 @SaCheckPermission（order:view / product:create 等）
--       完全不一致。admin 登录后 Sa-Token 权限列表里没有真实校验码，
--       业务模块所有接口 403。
--
-- 实际权限码来源（21 处注解，12 个编码）：
--   big-business/.../controller/BizProductController.java
--   big-business/.../controller/BizOrderController.java
--   big-business/.../controller/BizInvoiceController.java
--
-- 幂等：可重复执行（INSERT IGNORE + 幂等 UPDATE）。
-- 数据库：cqc_db / MySQL 8+
-- =========================================================================

-- -------------------------------------------------------------------------
-- 1. 登记真实权限码（resource_type=1 API权限，module=business）
-- -------------------------------------------------------------------------
INSERT IGNORE INTO `sys_permission`
    (`perm_code`, `perm_name`, `resource_type`, `module`, `parent_id`, `sort`, `status`)
VALUES
('business:order:view',     '订单查看',   1, 'business', 0, 20, 1),
('business:order:create',   '订单新增',   1, 'business', 0, 21, 1),
('business:order:update',   '订单修改',   1, 'business', 0, 22, 1),
('business:order:delete',   '订单删除',   1, 'business', 0, 23, 1),
('business:product:view',   '产品查看',   1, 'business', 0, 30, 1),
('business:product:create', '产品新增',   1, 'business', 0, 31, 1),
('business:product:update', '产品修改',   1, 'business', 0, 32, 1),
('business:product:delete', '产品删除',   1, 'business', 0, 33, 1),
('business:invoice:view',   '发票查看',   1, 'business', 0, 40, 1),
('business:invoice:create', '发票新增',   1, 'business', 0, 41, 1),
('business:invoice:update', '发票修改',   1, 'business', 0, 42, 1),
('business:invoice:delete', '发票删除',   1, 'business', 0, 43, 1);

-- -------------------------------------------------------------------------
-- 2. 绑定 admin（超级管理员：business 全量）
--    admin 的 sys_user_role 绑定见 sys_auth.sql 种子数据（user_id=1, role_code='admin'）
-- -------------------------------------------------------------------------
INSERT IGNORE INTO `sys_role_permission` (`role_code`, `perm_code`)
SELECT 'admin', `perm_code` FROM `sys_permission`
WHERE `module` = 'business'
  AND `perm_code` IN ('business:rder:view', 'business:order:create', 'business:order:update', 'business:order:delete',
                      'business:product:view', 'business:product:create', 'business:product:update', 'business:product:delete',
                      'business:invoice:view', 'business:invoice:create', 'business:invoice:update', 'business:invoice:delete');

-- -------------------------------------------------------------------------
-- 3. 同步既有角色的既定策略（与 sys_auth.sql 保持一致）
--    manager：business 全量；user：只读（*:view）
-- -------------------------------------------------------------------------
INSERT IGNORE INTO `sys_role_permission` (`role_code`, `perm_code`)
SELECT 'manager', `perm_code` FROM `sys_permission`
WHERE `module` = 'business'
  AND `perm_code` IN ('order:view', 'order:create', 'order:update', 'order:delete',
                      'product:view', 'product:create', 'product:update', 'product:delete',
                      'invoice:view', 'invoice:create', 'invoice:update', 'invoice:delete');

INSERT IGNORE INTO `sys_role_permission` (`role_code`, `perm_code`)
SELECT 'user', `perm_code` FROM `sys_permission`
WHERE `module` = 'business' AND `perm_code` LIKE '%:view';

-- -------------------------------------------------------------------------
-- 4. 停用旧种子编码（无任何 Controller 引用；不物理删除，保留审计轨迹）
--    selectPermissionCodesByUserId 仅取 status=1，停用后立即从权限列表消失
-- -------------------------------------------------------------------------
UPDATE `sys_permission` SET `status` = 0
WHERE `module` = 'business'
  AND `perm_code` IN ('business:order:list',   'business:order:create',  'business:order:update',
                      'business:order:delete', 'business:order:audit',
                      'business:product:list', 'business:product:create','business:product:update',
                      'business:product:delete',
                      'business:invoice:list', 'business:invoice:create','business:invoice:update',
                      'business:invoice:delete','business:invoice:audit');

-- -------------------------------------------------------------------------
-- 6. 补充 auth:user:assignRole（前端 UserList.vue 模板在用，旧种子缺失）
--    admin 全量绑定见 sys_auth.sql 的「admin 拥有全部权限」段，此处幂等兜底
-- -------------------------------------------------------------------------
INSERT IGNORE INTO `sys_permission`
    (`perm_code`, `perm_name`, `resource_type`, `module`, `parent_id`, `sort`, `status`)
VALUES ('auth:user:assignRole', '分配角色', 1, 'auth', 0, 21, 1);

INSERT IGNORE INTO `sys_role_permission` (`role_code`, `perm_code`)
SELECT 'admin', `perm_code` FROM `sys_permission`
WHERE `perm_code` = 'auth:user:assignRole';

-- 角色管理/权限管理页所需的补充权限码（前端按钮守卫在用，旧种子缺失）
INSERT IGNORE INTO `sys_permission`
    (`perm_code`, `perm_name`, `resource_type`, `module`, `parent_id`, `sort`, `status`)
VALUES
('auth:role:assignPerm', '分配权限', 1, 'auth', 0, 22, 1),
('auth:perm:create',     '新增权限', 1, 'auth', 0, 23, 1),
('auth:perm:update',     '修改权限', 1, 'auth', 0, 24, 1),
('auth:perm:delete',     '删除权限', 1, 'auth', 0, 25, 1);

INSERT IGNORE INTO `sys_role_permission` (`role_code`, `perm_code`)
SELECT 'admin', `perm_code` FROM `sys_permission`
WHERE `perm_code` IN ('auth:role:assignPerm', 'auth:perm:create', 'auth:perm:update', 'auth:perm:delete');

-- 部门管理页所需权限码（存量库实测缺 auth:dept:list，DeptList.vue 页面/接口守卫在用）
INSERT IGNORE INTO `sys_permission`
    (`perm_code`, `perm_name`, `resource_type`, `module`, `parent_id`, `sort`, `status`)
VALUES ('auth:dept:list', '部门列表', 1, 'auth', 0, 14, 1);

INSERT IGNORE INTO `sys_role_permission` (`role_code`, `perm_code`)
SELECT 'admin', `perm_code` FROM `sys_permission`
WHERE `perm_code` = 'auth:dept:list';

-- manager 的 auth 只读清单（sys_auth.sql 种子含 auth:dept:list，存量库幂等对齐）
INSERT IGNORE INTO `sys_role_permission` (`role_code`, `perm_code`)
SELECT 'manager', `perm_code` FROM `sys_permission`
WHERE `perm_code` = 'auth:dept:list';

-- 登录审计日志查询权限码（仅 admin，manager 不授审计权限）
INSERT IGNORE INTO `sys_permission`
    (`perm_code`, `perm_name`, `resource_type`, `module`, `parent_id`, `sort`, `status`)
VALUES ('auth:loginlog:list', '登录日志', 1, 'auth', 0, 26, 1);

INSERT IGNORE INTO `sys_role_permission` (`role_code`, `perm_code`)
SELECT 'admin', `perm_code` FROM `sys_permission`
WHERE `perm_code` = 'auth:loginlog:list';

-- -------------------------------------------------------------------------
-- 7. 验证：应返回 12 行，全部 status=1 且 role_code 含 admin
-- -------------------------------------------------------------------------
SELECT p.`perm_code`, p.`perm_name`, p.`status`,
       GROUP_CONCAT(rp.`role_code` ORDER BY rp.`role_code`) AS `bound_roles`
FROM `sys_permission` p
LEFT JOIN `sys_role_permission` rp ON rp.`perm_code` = p.`perm_code`
WHERE p.`module` = 'business'
GROUP BY p.`perm_code`, p.`perm_name`, p.`status`
ORDER BY p.`sort`;
