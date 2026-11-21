-- =========================================================================
-- 认证模块数据库建表脚本（big-auth）
-- 严格对齐线上真实库结构（基于 2026-11-18 schema dump）
-- 数据库: cqc_db / MySQL 8+ / utf8mb4_unicode_ci / InnoDB
--
-- 权限模型覆盖：
--   RBAC（5表）: sys_user → sys_user_role → sys_role → sys_role_permission → sys_permission
--   菜单级:     sys_role_menu → sys_menu（menu_type 区分目录/菜单/按钮）
--   数据级:     sys_role.data_scope + 业务表 dept_id/tenant_id + DataScopeInterceptor
--   多租户:     sys_user.tenant_id + 业务表 tenant_id（TenantLineHandler 待实现）
--   ABAC/PBAC:  big_vault_policy（Vault 密钥模块专用策略引擎，另见 vault_schema.sql）
-- =========================================================================

-- -------------------------------------------------------------------------
-- 1. 用户表
-- -------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `sys_user` (
    `id`              bigint       NOT NULL AUTO_INCREMENT,
    `username`        varchar(64)  NOT NULL COMMENT '登录账号',
    `password`        varchar(128) NOT NULL COMMENT 'BCrypt 加密',
    `nickname`        varchar(64)  DEFAULT NULL COMMENT '显示昵称',
    `avatar`          varchar(256) DEFAULT NULL COMMENT '头像URL',
    `email`           varchar(128) DEFAULT NULL COMMENT '邮箱',
    `phone`           varchar(32)  DEFAULT NULL COMMENT '手机号',
    `dept_id`         bigint       DEFAULT NULL COMMENT '部门ID（关联 sys_dept.id）',
    `tenant_id`       varchar(32)  DEFAULT NULL COMMENT '租户ID（关联 sys_tenant.id）',
    `status`          tinyint      DEFAULT '1' COMMENT '0-禁用 1-启用',
    `pwd_expire_time` datetime     DEFAULT NULL COMMENT '密码过期时间',
    `last_login_time` datetime     DEFAULT NULL COMMENT '最后登录时间',
    `last_login_ip`   varchar(64)  DEFAULT NULL COMMENT '最后登录IP',
    `create_time`     datetime     DEFAULT CURRENT_TIMESTAMP,
    `update_time`     datetime     DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_username` (`username`),
    KEY `idx_dept_id` (`dept_id`),
    KEY `idx_tenant_id` (`tenant_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='系统用户表';

-- -------------------------------------------------------------------------
-- 2. 角色表
--    data_scope 数据权限范围:
--      1 = ALL         全部数据（admin 默认）
--      2 = DEPT_AND_SUB 本部门及子部门
--      3 = DEPT_ONLY   仅本部门
--      4 = SELF        仅本人
--      5 = CUSTOM      自定义（配合 sys_role_data_scope 扩展表）
-- -------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `sys_role` (
    `id`            bigint       NOT NULL AUTO_INCREMENT,
    `role_code`     varchar(64)  NOT NULL COMMENT '角色编码',
    `role_name`     varchar(128) NOT NULL COMMENT '角色显示名',
    `description`   varchar(256) DEFAULT NULL,
    `sort`          int          DEFAULT '0',
    `data_scope`    tinyint      DEFAULT '1' COMMENT '1-全部 2-本部门及子部门 3-仅本部门 4-仅本人 5-自定义',
    `status`        tinyint      DEFAULT '1' COMMENT '0-禁用 1-启用',
    `create_time`   datetime     DEFAULT CURRENT_TIMESTAMP,
    `update_time`   datetime     DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_role_code` (`role_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='系统角色表';

-- -------------------------------------------------------------------------
-- 3. 权限表（API / 菜单 / 按钮 三合一）
--    resource_type: 1=API权限（@SaCheckPermission） 2=菜单权限 3=按钮权限
--    三级树: module → parent_id 树 → perm_code 叶子
-- -------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `sys_permission` (
    `id`            bigint       NOT NULL AUTO_INCREMENT,
    `perm_code`     varchar(128) NOT NULL COMMENT '权限编码，与 Controller @SaCheckPermission 严格对齐',
    `perm_name`     varchar(128) NOT NULL COMMENT '权限显示名',
    `resource_type` tinyint      DEFAULT '1' COMMENT '1-API权限 2-菜单权限 3-按钮权限',
    `module`        varchar(64)  DEFAULT NULL COMMENT '所属模块: auth/business/vault/quartz/...',
    `parent_id`     bigint       DEFAULT '0' COMMENT '父权限ID（树形，0为顶级）',
    `sort`          int          DEFAULT '0',
    `status`        tinyint      DEFAULT '1' COMMENT '0-禁用 1-启用',
    `create_time`   datetime     DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_perm_code` (`perm_code`),
    KEY `idx_module` (`module`),
    KEY `idx_resource_type` (`resource_type`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='系统权限表';

-- -------------------------------------------------------------------------
-- 4. 用户-角色 中间表
-- -------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `sys_user_role` (
    `id`        bigint      NOT NULL AUTO_INCREMENT,
    `user_id`   bigint      NOT NULL,
    `role_code` varchar(64) NOT NULL,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_user_role` (`user_id`, `role_code`),
    KEY `idx_role_code` (`role_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='用户角色中间表';

-- -------------------------------------------------------------------------
-- 5. 角色-权限 中间表
-- -------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `sys_role_permission` (
    `id`        bigint       NOT NULL AUTO_INCREMENT,
    `role_code` varchar(64)  NOT NULL,
    `perm_code` varchar(128) NOT NULL,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_role_perm` (`role_code`, `perm_code`),
    KEY `idx_perm_code` (`perm_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='角色权限中间表';

-- -------------------------------------------------------------------------
-- 6. 菜单表（前端动态路由 + 按钮级权限）
--    menu_type: 1=目录 2=菜单 3=按钮
--    perms: 当 menu_type=3 时，关联 sys_permission.perm_code
-- -------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `sys_menu` (
    `id`          bigint       NOT NULL AUTO_INCREMENT,
    `parent_id`   bigint       DEFAULT '0' COMMENT '父菜单ID，0为顶级',
    `menu_name`   varchar(128) NOT NULL COMMENT '菜单显示名',
    `menu_code`   varchar(64)  NOT NULL COMMENT '菜单编码',
    `path`        varchar(256) DEFAULT NULL COMMENT '前端路由路径',
    `component`   varchar(256) DEFAULT NULL COMMENT '前端组件路径',
    `icon`        varchar(64)  DEFAULT NULL COMMENT '菜单图标',
    `menu_type`   tinyint      DEFAULT '1' COMMENT '1-目录 2-菜单 3-按钮',
    `sort`        int          DEFAULT '0' COMMENT '排序',
    `visible`     tinyint      DEFAULT '1' COMMENT '0-隐藏 1-显示',
    `status`      tinyint      DEFAULT '1' COMMENT '0-禁用 1-启用',
    `perms`       varchar(128) DEFAULT NULL COMMENT '按钮关联的权限编码（menu_type=3时使用）',
    `create_time` datetime     DEFAULT CURRENT_TIMESTAMP,
    `update_time` datetime     DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_menu_code` (`menu_code`),
    KEY `idx_parent_id` (`parent_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='系统菜单表';

-- -------------------------------------------------------------------------
-- 7. 角色-菜单 中间表
-- -------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `sys_role_menu` (
    `id`        bigint      NOT NULL AUTO_INCREMENT,
    `role_code` varchar(64) NOT NULL,
    `menu_id`   bigint      NOT NULL,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_role_menu` (`role_code`, `menu_id`),
    KEY `idx_menu_id` (`menu_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='角色菜单中间表';

-- -------------------------------------------------------------------------
-- 8. 部门表（数据权限 DEPT_AND_SUB / DEPT_ONLY 的树形基础）
--    sys_user.dept_id 外键来源
-- -------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `sys_dept` (
    `id`          bigint       NOT NULL AUTO_INCREMENT,
    `parent_id`   bigint       DEFAULT '0' COMMENT '父部门ID，0为顶级',
    `dept_name`   varchar(128) NOT NULL COMMENT '部门名称',
    `dept_code`   varchar(64)  NOT NULL COMMENT '部门编码',
    `leader`      varchar(64)  DEFAULT NULL COMMENT '负责人',
    `phone`       varchar(32)  DEFAULT NULL COMMENT '联系电话',
    `email`       varchar(128) DEFAULT NULL COMMENT '邮箱',
    `sort`        int          DEFAULT '0' COMMENT '排序',
    `status`      tinyint      DEFAULT '1' COMMENT '0-禁用 1-启用',
    `create_time` datetime     DEFAULT CURRENT_TIMESTAMP,
    `update_time` datetime     DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_dept_code` (`dept_code`),
    KEY `idx_parent_id` (`parent_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='部门表';

-- -------------------------------------------------------------------------
-- 9. 租户表（多租户 SaaS 基础）
--    sys_user.tenant_id 外键来源
-- -------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `sys_tenant` (
    `id`              varchar(32)  NOT NULL COMMENT '租户ID（雪花或UUID）',
    `tenant_name`     varchar(128) NOT NULL COMMENT '租户名称',
    `tenant_code`     varchar(64)  NOT NULL COMMENT '租户编码',
    `contact_name`    varchar(64)  DEFAULT NULL COMMENT '联系人',
    `contact_phone`   varchar(32)  DEFAULT NULL COMMENT '联系电话',
    `contact_email`   varchar(128) DEFAULT NULL COMMENT '联系邮箱',
    `expire_time`     datetime     DEFAULT NULL COMMENT '租户过期时间',
    `max_user_count`  int          DEFAULT NULL COMMENT '最大用户数（NULL=不限）',
    `status`          tinyint      DEFAULT '1' COMMENT '0-禁用 1-启用',
    `create_time`     datetime     DEFAULT CURRENT_TIMESTAMP,
    `update_time`     datetime     DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_tenant_code` (`tenant_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='租户表';

-- -------------------------------------------------------------------------
-- 10. 登录审计日志
-- -------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `sys_login_log` (
    `id`             bigint       NOT NULL AUTO_INCREMENT,
    `user_id`        bigint       DEFAULT NULL COMMENT '用户ID',
    `username`       varchar(64)  DEFAULT NULL COMMENT '登录账号',
    `login_status`   tinyint      NOT NULL COMMENT '1-成功 0-失败 2-退出登录 3-强制退出 4-其他异常',
    `fail_reason`    varchar(256) DEFAULT NULL COMMENT '失败原因',
    `login_ip`       varchar(64)  DEFAULT NULL COMMENT '登录IP',
    `login_location` varchar(128) DEFAULT NULL COMMENT 'IP归属地（预留）',
    `user_agent`     varchar(512) DEFAULT NULL COMMENT '浏览器UA',
    `login_time`     datetime     DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    KEY `idx_user_id` (`user_id`),
    KEY `idx_login_time` (`login_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='登录审计日志';

-- =========================================================================
-- 种子数据
-- =========================================================================

-- 租户（默认单租户）
INSERT IGNORE INTO `sys_tenant` (`id`, `tenant_name`, `tenant_code`, `status`)
VALUES ('default', '默认租户', 'DEFAULT', 1);

-- 部门（默认根部门）
INSERT IGNORE INTO `sys_dept` (`id`, `parent_id`, `dept_name`, `dept_code`, `sort`, `status`)
VALUES (1, 0, '总公司', 'ROOT', 1, 1);

-- admin 用户（密码: admin123）
INSERT IGNORE INTO `sys_user` (`id`, `username`, `password`, `nickname`, `dept_id`, `tenant_id`, `status`)
VALUES (1, 'admin', '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy', '超级管理员', 1, 'default', 1);

-- 角色
INSERT IGNORE INTO `sys_role` (`id`, `role_code`, `role_name`, `description`, `sort`, `data_scope`, `status`) VALUES
(1, 'admin',  '超级管理员', '拥有系统全部权限', 1, 1, 1),
(2, 'manager', '部门经理',   '本部门及子部门数据权限', 2, 2, 1),
(3, 'user',    '普通用户',   '仅本人数据权限', 3, 4, 1);

-- 用户-角色
INSERT IGNORE INTO `sys_user_role` (`user_id`, `role_code`) VALUES (1, 'admin');

-- 权限（auth + business 全量）
INSERT IGNORE INTO `sys_permission` (`perm_code`, `perm_name`, `resource_type`, `module`, `parent_id`, `sort`, `status`) VALUES
-- Auth 模块 - 用户管理
('auth:user:list',   '用户列表',   1, 'auth', 0,  1, 1),
('auth:user:create', '创建用户',   1, 'auth', 0,  2, 1),
('auth:user:update', '修改用户',   1, 'auth', 0,  3, 1),
('auth:user:delete', '删除用户',   1, 'auth', 0,  4, 1),
('auth:user:assignRole', '分配角色', 1, 'auth', 0, 21, 1),
('auth:role:assignPerm', '分配权限', 1, 'auth', 0, 22, 1),
('auth:perm:create',  '新增权限',   1, 'auth', 0, 23, 1),
('auth:perm:update',  '修改权限',   1, 'auth', 0, 24, 1),
('auth:perm:delete',  '删除权限',   1, 'auth', 0, 25, 1),
('auth:loginlog:list', '登录日志',  1, 'auth', 0, 26, 1),
('auth:dict:list',    '字典查询',  1, 'auth', 0, 27, 1),
('auth:dict:refresh', '字典缓存刷新', 1, 'auth', 0, 28, 1),
('auth:dict:create',  '新增字典',  1, 'auth', 0, 29, 1),
('auth:dict:update',  '编辑字典',  1, 'auth', 0, 30, 1),
('auth:dict:delete',  '删除字典',  1, 'auth', 0, 31, 1),
-- Auth 模块 - 角色管理
('auth:role:list',   '角色列表',   1, 'auth', 0,  5, 1),
('auth:role:create', '创建角色',   1, 'auth', 0,  6, 1),
('auth:role:update', '修改角色',   1, 'auth', 0,  7, 1),
('auth:role:delete', '删除角色',   1, 'auth', 0,  8, 1),
-- Auth 模块 - 权限管理
('auth:perm:list',   '权限列表',   1, 'auth', 0,  9, 1),
('auth:menu:list',   '菜单列表',   1, 'auth', 0, 10, 1),
('auth:menu:create', '创建菜单',   1, 'auth', 0, 11, 1),
('auth:menu:update', '修改菜单',   1, 'auth', 0, 12, 1),
('auth:menu:delete', '删除菜单',   1, 'auth', 0, 13, 1),
('auth:dept:list',   '部门列表',   1, 'auth', 0, 14, 1),
('auth:dept:create', '新增部门',   1, 'auth', 0, 15, 1),
('auth:dept:update', '修改部门',   1, 'auth', 0, 16, 1),
('auth:dept:delete', '删除部门',   1, 'auth', 0, 17, 1),
('auth:tenant:list', '租户列表',   1, 'auth', 0, 18, 1),
-- Business 模块（编码与 big-business Controller 实际 @SaCheckPermission 严格对齐：
-- BizProductController / BizOrderController / BizInvoiceController，2026-11-21 校准）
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

-- admin 拥有全部权限
INSERT IGNORE INTO `sys_role_permission` (`role_code`, `perm_code`)
SELECT 'admin', `perm_code` FROM `sys_permission`;

-- manager 拥有 business 全部 + auth 只读
INSERT IGNORE INTO `sys_role_permission` (`role_code`, `perm_code`)
SELECT 'manager', `perm_code` FROM `sys_permission`
WHERE `module` = 'business'
   OR (`module` = 'auth' AND `perm_code` IN ('auth:user:list', 'auth:role:list', 'auth:perm:list', 'auth:menu:list', 'auth:dept:list', 'auth:dict:list', 'auth:dict:create', 'auth:dict:update'));

-- user 只有 business 只读
INSERT IGNORE INTO `sys_role_permission` (`role_code`, `perm_code`)
SELECT 'user', `perm_code` FROM `sys_permission`
WHERE `module` = 'business' AND `perm_code` LIKE '%:view';