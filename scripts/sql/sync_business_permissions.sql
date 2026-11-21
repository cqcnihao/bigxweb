-- =========================================================================
-- 权限对齐脚本（存量库增量补丁 / 2026-11-21）
--
-- 覆盖模块：big-business + big-auth
-- 用途：    存量库（已通过旧 sys_auth.sql 初始化）缺失/错误的权限码
--           一次性补齐、修正角色绑定、停用废弃编码。
--           全新建库直接跑 sys_auth.sql 即可，本脚本不需要。
--
-- 实际权限码来源（全量 Controller @SaCheckPermission 注解扫描）：
--   big-business/.../controller/
--     BizProductController.java   21 处 / 12 个去重编码
--     BizOrderController.java
--     BizInvoiceController.java
--   big-auth/.../controller/
--     SysUserController / SysRoleController / SysPermController / SysMenuController
--     SysDeptController / SysLoginLogController / SysDictController
--
-- 幂等：INSERT IGNORE + 精确 UPDATE，可重复执行。
-- 数据库：cqc_db / MySQL 8+
-- =========================================================================

-- -------------------------------------------------------------------------
-- 1. 登记 business 模块真实权限码（resource_type=1 API权限，module=business）
--    与 BizProductController / BizOrderController / BizInvoiceController
--    中 @SaCheckPermission 注解严格一致，全部带 business: 前缀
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
  AND `perm_code` IN ('business:order:view',     'business:order:create',
                      'business:order:update',   'business:order:delete',
                      'business:product:view',   'business:product:create',
                      'business:product:update', 'business:product:delete',
                      'business:invoice:view',   'business:invoice:create',
                      'business:invoice:update', 'business:invoice:delete');

-- -------------------------------------------------------------------------
-- 3. 同步既有角色的既定策略（与 sys_auth.sql 保持一致）
--    manager：business 全量；user：只读（*:view）
-- -------------------------------------------------------------------------
INSERT IGNORE INTO `sys_role_permission` (`role_code`, `perm_code`)
SELECT 'manager', `perm_code` FROM `sys_permission`
WHERE `module` = 'business'
  AND `perm_code` IN ('business:order:view',     'business:order:create',
                      'business:order:update',   'business:order:delete',
                      'business:product:view',   'business:product:create',
                      'business:product:update', 'business:product:delete',
                      'business:invoice:view',   'business:invoice:create',
                      'business:invoice:update', 'business:invoice:delete');

INSERT IGNORE INTO `sys_role_permission` (`role_code`, `perm_code`)
SELECT 'user', `perm_code` FROM `sys_permission`
WHERE `module` = 'business' AND `perm_code` LIKE '%:view';

-- -------------------------------------------------------------------------
-- 4. 停用旧种子废弃编码（无任何 Controller 引用；不物理删除，保留审计轨迹）
--    注意：只停不带模块前缀的旧编码（如 order:view / product:create），
--          带 business: 前缀但不带实际引用的旧编码也一并停用。
--          新的 business:order:view 等已在上方 INSERT IGNORE 登记，不受影响。
--    selectPermissionCodesByUserId 仅取 status=1，停用后立即从权限列表消失
-- -------------------------------------------------------------------------
UPDATE `sys_permission` SET `status` = 0
WHERE (`module` = 'business' AND `perm_code` IN (
          'order:view',   'order:create',  'order:update',   'order:delete',
          'product:view', 'product:create','product:update', 'product:delete',
          'invoice:view', 'invoice:create','invoice:update', 'invoice:delete',
          'business:order:list',   'business:order:audit',
          'business:product:list',
          'business:invoice:list', 'business:invoice:audit')
      );

-- -------------------------------------------------------------------------
-- 5. 补充 auth 模块权限码（Controller 在引用但旧种子缺失）
--    以下编码均从 big-auth Controller @SaCheckPermission 扫描而来
-- -------------------------------------------------------------------------

-- 用户管理：分配角色按钮
INSERT IGNORE INTO `sys_permission`
    (`perm_code`, `perm_name`, `resource_type`, `module`, `parent_id`, `sort`, `status`)
VALUES ('auth:user:assignRole', '分配角色', 1, 'auth', 0, 21, 1);

INSERT IGNORE INTO `sys_role_permission` (`role_code`, `perm_code`)
SELECT 'admin', `perm_code` FROM `sys_permission`
WHERE `perm_code` = 'auth:user:assignRole';

-- 角色管理：分配权限按钮 + 权限管理页新增/修改/删除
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

-- 部门列表（DeptList.vue 页面/接口守卫在用）
INSERT IGNORE INTO `sys_permission`
    (`perm_code`, `perm_name`, `resource_type`, `module`, `parent_id`, `sort`, `status`)
VALUES ('auth:dept:list', '部门列表', 1, 'auth', 0, 14, 1);

INSERT IGNORE INTO `sys_role_permission` (`role_code`, `perm_code`)
SELECT 'admin', `perm_code` FROM `sys_permission`
WHERE `perm_code` = 'auth:dept:list';

INSERT IGNORE INTO `sys_role_permission` (`role_code`, `perm_code`)
SELECT 'manager', `perm_code` FROM `sys_permission`
WHERE `perm_code` = 'auth:dept:list';

-- 登录审计日志查询（仅 admin，manager 不授审计权限）
INSERT IGNORE INTO `sys_permission`
    (`perm_code`, `perm_name`, `resource_type`, `module`, `parent_id`, `sort`, `status`)
VALUES ('auth:loginlog:list', '登录日志', 1, 'auth', 0, 26, 1);

INSERT IGNORE INTO `sys_role_permission` (`role_code`, `perm_code`)
SELECT 'admin', `perm_code` FROM `sys_permission`
WHERE `perm_code` = 'auth:loginlog:list';

-- 字典管理全量（5 个权限码，SysDictController 所有 @SaCheckPermission 覆盖）
-- manager 授予 list / create / update（可查看和增改字典），不授予 delete / refresh
INSERT IGNORE INTO `sys_permission`
    (`perm_code`, `perm_name`, `resource_type`, `module`, `parent_id`, `sort`, `status`)
VALUES
    ('auth:dict:list',    '字典查询',      1, 'auth', 0, 27, 1),
    ('auth:dict:refresh', '字典缓存刷新',  1, 'auth', 0, 28, 1),
    ('auth:dict:create',  '新增字典',      1, 'auth', 0, 29, 1),
    ('auth:dict:update',  '编辑字典',      1, 'auth', 0, 30, 1),
    ('auth:dict:delete',  '删除字典',      1, 'auth', 0, 31, 1);

INSERT IGNORE INTO `sys_role_permission` (`role_code`, `perm_code`)
SELECT 'admin', `perm_code` FROM `sys_permission`
WHERE `perm_code` IN ('auth:dict:list', 'auth:dict:refresh', 'auth:dict:create', 'auth:dict:update', 'auth:dict:delete');

INSERT IGNORE INTO `sys_role_permission` (`role_code`, `perm_code`)
SELECT 'manager', `perm_code` FROM `sys_permission`
WHERE `perm_code` IN ('auth:dict:list', 'auth:dict:create', 'auth:dict:update');

-- -------------------------------------------------------------------------
-- 6. 验证查询
-- -------------------------------------------------------------------------

-- 6.1 business 模块：应返回 12 行，全部 status=1 且 role_code 含 admin + manager
SELECT p.`perm_code`, p.`perm_name`, p.`status`,
       GROUP_CONCAT(rp.`role_code` ORDER BY rp.`role_code`) AS `bound_roles`
FROM `sys_permission` p
LEFT JOIN `sys_role_permission` rp ON rp.`perm_code` = p.`perm_code`
WHERE p.`module` = 'business' AND p.`status` = 1
GROUP BY p.`perm_code`, p.`perm_name`, p.`status`
ORDER BY p.`sort`;

-- 6.2 auth 模块新增/补齐的权限码：应有数据
SELECT p.`perm_code`, p.`perm_name`, p.`module`, p.`sort`, p.`status`,
       GROUP_CONCAT(rp.`role_code` ORDER BY rp.`role_code`) AS `bound_roles`
FROM `sys_permission` p
LEFT JOIN `sys_role_permission` rp ON rp.`perm_code` = p.`perm_code`
WHERE p.`perm_code` IN (
    'auth:user:assignRole', 'auth:role:assignPerm',
    'auth:perm:create', 'auth:perm:update', 'auth:perm:delete',
    'auth:dept:list', 'auth:loginlog:list',
    'auth:dict:list', 'auth:dict:refresh', 'auth:dict:create', 'auth:dict:update', 'auth:dict:delete'
)
GROUP BY p.`perm_code`, p.`perm_name`, p.`module`, p.`sort`, p.`status`
ORDER BY p.`sort`;

-- 6.3 废弃旧编码：应全部 status=0
SELECT `perm_code`, `status` FROM `sys_permission`
WHERE `module` = 'business' AND `status` = 0
ORDER BY `perm_code`;