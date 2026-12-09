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
    `password`        varchar(128) NOT NULL COMMENT 'BCrypt 加密（存在 salt 列时为 BCrypt(salt+明文)）',
    `salt`            varchar(32)  DEFAULT NULL COMMENT '密码盐（hex 16B；BCrypt 自带盐外的第二重盐，存量数据为 NULL 兼容旧校验）',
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
-- 9. 部门-角色 中间表（部门级权限扩展）
--    与 sys_user_role 对齐，额外维度 dept_id
--    某部门分配角色后，该部门下所有用户自动继承这些角色的功能/数据权限
--    用户最终角色集 = sys_user_role UNION sys_dept_role（按用户 dept_id 过滤）
--    用户最终 data_scope = 所有角色中取最小值（最严格）
-- -------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `sys_dept_role` (
    `id`        bigint      NOT NULL AUTO_INCREMENT,
    `dept_id`   bigint      NOT NULL,
    `role_code` varchar(64) NOT NULL,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_dept_role` (`dept_id`, `role_code`),
    KEY `idx_role_code` (`role_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='部门角色中间表（部门级权限）';

-- -------------------------------------------------------------------------
-- 10. 租户表（多租户 SaaS 基础）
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

-- =========================================================================
-- 增量迁移：sys_user.salt（2026-12-03 高风险修复配套）
-- 存量库执行（新库跑上面的 CREATE TABLE 已含该列，勿重复执行）：
ALTER TABLE `sys_user`
    ADD COLUMN `salt` varchar(32) DEFAULT NULL COMMENT '密码盐（hex 16B）' AFTER `password`;
-- 存量数据 salt 保持 NULL：登录校验兼容无盐旧哈希；用户下次改密/被重置时自动写入盐
-- =========================================================================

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

-- =========================================================================
-- 流程模块（flow）权限码合并（2026-11-26）
-- -------------------------------------------------------------------------
-- 背景：big-flow 所有 Controller 的 @SaCheckPermission 经
--   DelegatingStpInterface → SaTokenPermissionLoader 校验，数据来源是
--   本库 sys_permission（并非 big-flow 的 flow_permission 表，那三张表
--   仅被展示类 Controller 读写，不参与鉴权）。
-- 把 flow:xxx 码补录到 sys_permission 即完成权限体系统一：
--   1) big-flow 后端鉴权自动生效；
--   2) 登录响应 permissions 直接包含 flow:xxx，前端无需二次请求。
-- 幂等：全部 INSERT IGNORE，可对已部署库重复执行。
-- =========================================================================

INSERT IGNORE INTO `sys_permission` (`perm_code`, `perm_name`, `resource_type`, `module`, `parent_id`, `sort`, `status`) VALUES
('flow:definition:list',    '查看流程定义', 1, 'flow', 0,  1, 1),
('flow:definition:create',  '创建流程定义', 1, 'flow', 0,  2, 1),
('flow:definition:update',  '修改流程定义', 1, 'flow', 0,  3, 1),
('flow:definition:delete',  '删除流程定义', 1, 'flow', 0,  4, 1),
('flow:definition:publish', '发布流程定义', 1, 'flow', 0,  5, 1),
('flow:definition:suspend', '停用流程定义', 1, 'flow', 0,  6, 1),
('flow:definition:resume',  '恢复流程定义', 1, 'flow', 0,  7, 1),
('flow:instance:start',     '发起流程',     1, 'flow', 0, 10, 1),
('flow:instance:list',      '查看流程实例', 1, 'flow', 0, 11, 1),
('flow:instance:my',        '查看我的流程', 1, 'flow', 0, 12, 1),
('flow:instance:terminate', '终止流程',     1, 'flow', 0, 13, 1),
('flow:instance:suspend',   '挂起流程',     1, 'flow', 0, 14, 1),
('flow:instance:resume',    '恢复流程',     1, 'flow', 0, 15, 1),
('flow:instance:diagram',   '查看流程图',   1, 'flow', 0, 16, 1),
('flow:instance:approvals', '查看审批记录', 1, 'flow', 0, 17, 1),
('flow:instance:urge',      '催办流程',     1, 'flow', 0, 18, 1),
('flow:instance:withdraw',  '撤回流程',     1, 'flow', 0, 19, 1),
('flow:task:pending',       '查看待办任务', 1, 'flow', 0, 20, 1),
('flow:task:claimable',     '查看可拾取任务', 1, 'flow', 0, 21, 1),
('flow:task:completed',     '查看已办任务', 1, 'flow', 0, 22, 1),
('flow:task:list',          '查看任务列表', 1, 'flow', 0, 23, 1),
('flow:task:claim',         '拾取任务',     1, 'flow', 0, 24, 1),
('flow:task:unclaim',       '归还任务',     1, 'flow', 0, 25, 1),
('flow:task:complete',      '审批任务',     1, 'flow', 0, 26, 1),
('flow:task:transfer',      '转办任务',     1, 'flow', 0, 27, 1),
('flow:task:delegate',      '委派任务',     1, 'flow', 0, 28, 1),
('flow:task:reject',        '驳回任务',     1, 'flow', 0, 29, 1),
('flow:task:addSign',       '加签任务',     1, 'flow', 0, 30, 1),
('flow:task:cc',            '抄送/知会',    1, 'flow', 0, 31, 1),
('flow:category:create',    '创建流程分类', 1, 'flow', 0, 40, 1),
('flow:category:update',    '修改流程分类', 1, 'flow', 0, 41, 1),
('flow:category:delete',    '删除流程分类', 1, 'flow', 0, 42, 1),
('flow:form:create',        '创建表单',     1, 'flow', 0, 45, 1),
('flow:form:update',        '修改表单',     1, 'flow', 0, 46, 1),
('flow:form:publish',       '发布表单',     1, 'flow', 0, 47, 1),
('flow:form:delete',        '删除表单',     1, 'flow', 0, 48, 1),
('flow:template:list',      '查看审批模板', 1, 'flow', 0, 50, 1),
('flow:template:create',    '创建审批模板', 1, 'flow', 0, 51, 1),
('flow:template:update',    '修改审批模板', 1, 'flow', 0, 52, 1),
('flow:template:delete',    '删除审批模板', 1, 'flow', 0, 53, 1),
('flow:statistics:dashboard','查看仪表板',  1, 'flow', 0, 60, 1),
('flow:statistics:timeout', '查看超时任务', 1, 'flow', 0, 61, 1),
('flow:version:publish',    '发布版本',     1, 'flow', 0, 62, 1),
('flow:version:rollback',   '回滚版本',     1, 'flow', 0, 63, 1),
('flow:migration:manage',   '管理流程迁移', 1, 'flow', 0, 65, 1),
('flow:migration:list',     '查看归档列表', 1, 'flow', 0, 66, 1),
('flow:migration:restore',  '恢复归档实例', 1, 'flow', 0, 67, 1),
('flow:migration:stats',    '查看归档统计', 1, 'flow', 0, 68, 1),
('flow:sla:list',           '查看SLA配置',  1, 'flow', 0, 70, 1),
('flow:sla:create',         '创建SLA配置',  1, 'flow', 0, 71, 1),
('flow:sla:update',         '修改SLA配置',  1, 'flow', 0, 72, 1),
('flow:sla:delete',         '删除SLA配置',  1, 'flow', 0, 73, 1),
('flow:sla:check',          '执行SLA检查',  1, 'flow', 0, 74, 1),
('flow:log:list',           '查看操作日志', 1, 'flow', 0, 75, 1),
('flow:log:clean',          '清理操作日志', 1, 'flow', 0, 76, 1),
('flow:log:stats',          '查看日志统计', 1, 'flow', 0, 77, 1),
('flow:log:export',         '导出操作日志', 1, 'flow', 0, 78, 1),
('flow:role:assign',        '分配/取消角色', 1, 'flow', 0, 80, 1),
('flow:role:list',          '查看角色分配', 1, 'flow', 0, 81, 1),
('flow:consistency:check',  '触发一致性检查', 1, 'flow', 0, 82, 1),
('flow:attachment:manage',  '管理流程附件', 1, 'flow', 0, 83, 1),
('flow:notification:manage','管理我的通知', 1, 'flow', 0, 84, 1),
('flow:webhook:list',       '查看Webhook列表', 1, 'flow', 0, 90, 1),
('flow:webhook:view',       '查看Webhook详情', 1, 'flow', 0, 91, 1),
('flow:webhook:create',     '创建Webhook',  1, 'flow', 0, 92, 1),
('flow:webhook:update',     '更新Webhook',  1, 'flow', 0, 93, 1),
('flow:webhook:delete',     '删除Webhook',  1, 'flow', 0, 94, 1),
('flow:webhook:test',       '测试Webhook',  1, 'flow', 0, 95, 1),
('flow:webhook:trigger',    '手动触发Webhook', 1, 'flow', 0, 96, 1),
('flow:escalation:list',    '查看升级规则', 1, 'flow', 0, 100, 1),
('flow:escalation:view',    '查看升级规则详情', 1, 'flow', 0, 101, 1),
('flow:escalation:create',  '创建升级规则', 1, 'flow', 0, 102, 1),
('flow:escalation:update',  '更新升级规则', 1, 'flow', 0, 103, 1),
('flow:escalation:delete',  '删除升级规则', 1, 'flow', 0, 104, 1),
('flow:escalation:execute', '执行升级检查', 1, 'flow', 0, 105, 1),
('flow:variable:list',      '查看流程变量', 1, 'flow', 0, 110, 1),
('flow:variable:set',       '设置流程变量', 1, 'flow', 0, 111, 1),
('flow:variable:delete',    '删除流程变量', 1, 'flow', 0, 112, 1),
('flow:permission:manage',  '管理流程权限', 1, 'flow', 0, 115, 1),
('flow:candidate-group:list',          '查看候选组',     1, 'flow', 0, 120, 1),
('flow:candidate-group:create',        '创建候选组',     1, 'flow', 0, 121, 1),
('flow:candidate-group:update',        '更新候选组',     1, 'flow', 0, 122, 1),
('flow:candidate-group:delete',        '删除候选组',     1, 'flow', 0, 123, 1),
('flow:candidate-group:manage-members','管理候选组成员', 1, 'flow', 0, 124, 1);

-- admin 补齐全部流程权限（上面的 admin 全量 seed 在本节之前执行，需单独补）
INSERT IGNORE INTO `sys_role_permission` (`role_code`, `perm_code`)
SELECT 'admin', `perm_code` FROM `sys_permission` WHERE `module` = 'flow';

-- 流程角色（与 big-flow flow_role 五角色对齐，用户授权统一走 sys_user_role）
INSERT IGNORE INTO `sys_role` (`id`, `role_code`, `role_name`, `description`, `sort`, `data_scope`, `status`) VALUES
(11, 'flow_admin',    '流程管理员', '流程中心超级管理员，拥有全部流程权限', 11, 1, 1),
(12, 'flow_designer', '流程设计员', '负责流程定义的设计与发布',           12, 2, 1),
(13, 'flow_auditor',  '审批人员',   '处理待审批任务',                     13, 4, 1),
(14, 'flow_user',     '普通用户',   '可发起流程、查看自己的流程',         14, 4, 1),
(15, 'flow_viewer',   '流程查看员', '仅查看权限，无操作权限',             15, 3, 1);

-- flow_admin：全部流程权限
INSERT IGNORE INTO `sys_role_permission` (`role_code`, `perm_code`)
SELECT 'flow_admin', `perm_code` FROM `sys_permission` WHERE `module` = 'flow';

-- flow_designer：设计/发布/迁移/统计/日志等（对齐 big-flow seed）
INSERT IGNORE INTO `sys_role_permission` (`role_code`, `perm_code`) VALUES
('flow_designer', 'flow:definition:list'),
('flow_designer', 'flow:definition:create'),
('flow_designer', 'flow:definition:update'),
('flow_designer', 'flow:definition:publish'),
('flow_designer', 'flow:definition:suspend'),
('flow_designer', 'flow:definition:resume'),
('flow_designer', 'flow:category:create'),
('flow_designer', 'flow:category:update'),
('flow_designer', 'flow:category:delete'),
('flow_designer', 'flow:form:create'),
('flow_designer', 'flow:form:update'),
('flow_designer', 'flow:form:publish'),
('flow_designer', 'flow:form:delete'),
('flow_designer', 'flow:instance:list'),
('flow_designer', 'flow:instance:diagram'),
('flow_designer', 'flow:instance:approvals'),
('flow_designer', 'flow:task:list'),
('flow_designer', 'flow:task:completed'),
('flow_designer', 'flow:statistics:dashboard'),
('flow_designer', 'flow:version:publish'),
('flow_designer', 'flow:version:rollback'),
('flow_designer', 'flow:template:list'),
('flow_designer', 'flow:template:create'),
('flow_designer', 'flow:template:update'),
('flow_designer', 'flow:sla:list'),
('flow_designer', 'flow:sla:create'),
('flow_designer', 'flow:sla:update'),
('flow_designer', 'flow:log:list'),
('flow_designer', 'flow:log:stats'),
('flow_designer', 'flow:log:export'),
('flow_designer', 'flow:role:list'),
('flow_designer', 'flow:consistency:check'),
('flow_designer', 'flow:attachment:manage'),
('flow_designer', 'flow:notification:manage'),
('flow_designer', 'flow:webhook:list'),
('flow_designer', 'flow:webhook:view'),
('flow_designer', 'flow:escalation:list'),
('flow_designer', 'flow:escalation:view'),
('flow_designer', 'flow:variable:list'),
('flow_designer', 'flow:migration:list'),
('flow_designer', 'flow:migration:manage'),
('flow_designer', 'flow:migration:stats'),
('flow_designer', 'flow:candidate-group:list');

-- flow_auditor：任务审批 + 我的流程 + 通知
INSERT IGNORE INTO `sys_role_permission` (`role_code`, `perm_code`) VALUES
('flow_auditor', 'flow:task:pending'),
('flow_auditor', 'flow:task:claimable'),
('flow_auditor', 'flow:task:completed'),
('flow_auditor', 'flow:task:list'),
('flow_auditor', 'flow:task:claim'),
('flow_auditor', 'flow:task:unclaim'),
('flow_auditor', 'flow:task:complete'),
('flow_auditor', 'flow:task:reject'),
('flow_auditor', 'flow:task:transfer'),
('flow_auditor', 'flow:task:delegate'),
('flow_auditor', 'flow:task:addSign'),
('flow_auditor', 'flow:task:cc'),
('flow_auditor', 'flow:instance:list'),
('flow_auditor', 'flow:instance:my'),
('flow_auditor', 'flow:instance:diagram'),
('flow_auditor', 'flow:instance:approvals'),
('flow_auditor', 'flow:definition:list'),
('flow_auditor', 'flow:notification:manage');

-- flow_user：发起/撤回/催办 + 任务基础 + 收藏/通知
INSERT IGNORE INTO `sys_role_permission` (`role_code`, `perm_code`) VALUES
('flow_user', 'flow:instance:start'),
('flow_user', 'flow:instance:withdraw'),
('flow_user', 'flow:instance:my'),
('flow_user', 'flow:instance:list'),
('flow_user', 'flow:instance:diagram'),
('flow_user', 'flow:instance:approvals'),
('flow_user', 'flow:instance:urge'),
('flow_user', 'flow:task:pending'),
('flow_user', 'flow:task:claimable'),
('flow_user', 'flow:task:completed'),
('flow_user', 'flow:task:claim'),
('flow_user', 'flow:task:unclaim'),
('flow_user', 'flow:task:list'),
('flow_user', 'flow:definition:list'),
('flow_user', 'flow:attachment:manage'),
('flow_user', 'flow:notification:manage');

-- flow_viewer：只读
INSERT IGNORE INTO `sys_role_permission` (`role_code`, `perm_code`) VALUES
('flow_viewer', 'flow:definition:list'),
('flow_viewer', 'flow:instance:list'),
('flow_viewer', 'flow:instance:diagram'),
('flow_viewer', 'flow:instance:approvals'),
('flow_viewer', 'flow:task:list'),
('flow_viewer', 'flow:task:completed'),
('flow_viewer', 'flow:statistics:dashboard');

-- manager / user：流程只读 + 发起基础（可按需在角色管理页调整）
INSERT IGNORE INTO `sys_role_permission` (`role_code`, `perm_code`)
SELECT 'manager', `perm_code` FROM `sys_permission`
WHERE `module` = 'flow' AND (`perm_code` LIKE '%:list' OR `perm_code` IN ('flow:statistics:dashboard', 'flow:task:pending', 'flow:task:completed'));
INSERT IGNORE INTO `sys_role_permission` (`role_code`, `perm_code`)
SELECT 'user', `perm_code` FROM `sys_permission`
WHERE `perm_code` IN ('flow:definition:list', 'flow:instance:my', 'flow:instance:diagram', 'flow:task:pending', 'flow:task:completed', 'flow:notification:manage');

-- =========================================================================
-- 12. 日历与节假日（系统自己的工作日历）
--
-- 两表模型（region 维度预留多地区日历扩展，默认 CN）：
--   sys_holiday       节假日定义（来源/管理入口）：法定放假区间 + 调休上班区间
--   sys_calendar_day  日历日明细（物化视图）：按地区逐日的最终类型，供业务判定
--                                     （请假扣减、工单 SLA、审批超时等直接查此表）
--
-- day_type 判定优先级：4-调休上班 > 3-节假日 > 2-周末 > 1-工作日
-- 日历未初始化时查询接口自动生成当年基础日历（周一~周五为工作日，周六日为周末）
-- timezone：该地区参考时区（IANA），供业务侧将本地时刻换算为"日历日期"（仅信息字段）
-- =========================================================================
CREATE TABLE IF NOT EXISTS `sys_holiday` (
    `id`           bigint       NOT NULL AUTO_INCREMENT,
    `region`       varchar(32)  NOT NULL DEFAULT 'CN' COMMENT '地区编码（CN 全国；预留 CN-HK/US 等扩展）',
    `timezone`     varchar(64)  NULL DEFAULT 'Asia/Shanghai' COMMENT '地区参考时区（IANA，如 Asia/Shanghai）',
    `holiday_name` varchar(64)  NOT NULL COMMENT '节假日名称，如 春节',
    `holiday_type` tinyint      NOT NULL COMMENT '1-法定放假 2-调休上班',
    `holiday_kind` tinyint      NOT NULL DEFAULT 1 COMMENT '节日类别 1-国家法定 2-部分公民 3-地方/企业（与 holiday_type 正交，仅信息维度）',
    `start_date`   date         NOT NULL COMMENT '起始日',
    `end_date`     date         NOT NULL COMMENT '结束日（单日与 start_date 相同）',
    `year`         int          NOT NULL COMMENT '归属年份（按 start_date 取）',
    `remark`       varchar(256) DEFAULT NULL COMMENT '备注（如国务院办公厅安排依据）',
    `create_time`  datetime     DEFAULT CURRENT_TIMESTAMP,
    `update_time`  datetime     DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    KEY `idx_region_year` (`region`, `year`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='节假日定义表';

CREATE TABLE IF NOT EXISTS `sys_calendar_day` (
    `id`           bigint      NOT NULL AUTO_INCREMENT,
    `region`       varchar(32) NOT NULL DEFAULT 'CN' COMMENT '地区编码（与 sys_holiday.region 对应）',
    `calendar_date` date       NOT NULL COMMENT '日期',
    `year`         int         NOT NULL COMMENT '年',
    `month`        int         NOT NULL COMMENT '月 1-12',
    `day`          int         NOT NULL COMMENT '日 1-31',
    `week_day`     tinyint     NOT NULL COMMENT '星期 1-周一 … 7-周日',
    `day_type`     tinyint     NOT NULL COMMENT '1-工作日 2-周末 3-节假日 4-调休上班',
    `holiday_id`   bigint      DEFAULT NULL COMMENT '来源 sys_holiday.id（自然日/周末为 NULL）',
    `create_time`  datetime    DEFAULT CURRENT_TIMESTAMP,
    `update_time`  datetime    DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_region_date` (`region`, `calendar_date`),
    KEY `idx_year_month` (`region`, `year`, `month`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='系统日历日明细表';

-- 权限（查询/管理二分）
INSERT IGNORE INTO `sys_permission` (`perm_code`, `perm_name`, `resource_type`, `module`, `parent_id`, `sort`, `status`) VALUES
('auth:calendar:list',   '日历查询',   1, 'auth', 0,  60, 1),
('auth:calendar:manage', '节假日管理', 1, 'auth', 0,  61, 1);

-- 角色绑定（admin 全量绑定在上方第 11 节之前执行，新权限码需在此处单独补绑）
INSERT IGNORE INTO `sys_role_permission` (`role_code`, `perm_code`)
SELECT 'admin', `perm_code` FROM `sys_permission` WHERE `perm_code` LIKE 'auth:calendar%';

-- =========================================================================
-- 增量迁移：日历表 region/timezone（2026-12-03 多地区扩展）
-- 存量库执行（新库跑上面 CREATE TABLE 已含该列，勿重复执行）：
ALTER TABLE `sys_holiday`
    ADD COLUMN `region`   varchar(32) NOT NULL DEFAULT 'CN' COMMENT '地区编码' AFTER `id`,
    ADD COLUMN `timezone` varchar(64) NULL DEFAULT 'Asia/Shanghai' COMMENT '地区参考时区' AFTER `region`,
    DROP INDEX `idx_year`,
    ADD INDEX `idx_region_year` (`region`, `year`);
ALTER TABLE `sys_calendar_day`
    ADD COLUMN `region` varchar(32) NOT NULL DEFAULT 'CN' COMMENT '地区编码' AFTER `id`,
    DROP INDEX `uk_calendar_date`,
    ADD UNIQUE KEY `uk_region_date` (`region`, `calendar_date`),
    DROP INDEX `idx_year_month`,
    ADD INDEX `idx_year_month` (`region`, `year`, `month`);

-- 菜单节点对齐（消孤儿码 + 双轨一致；sys_menu.menu_code 唯一键保证幂等）
-- 页面节点（menu_type=2，门槛码 = auth:calendar:list）挂在「系统管理」(id=1) 下
INSERT IGNORE INTO `sys_menu`
    (`parent_id`, `menu_name`, `menu_code`, `path`, `component`, `icon`, `menu_type`, `sort`, `visible`, `status`, `perms`)
VALUES
    (1, '日历与节假日', 'auth-calendar', '/auth/calendar', 'auth/CalendarList', 'Calendar', 2, 71, 1, 1, 'auth:calendar:list');

SET @cal_page_id = (SELECT `id` FROM `sys_menu` WHERE `menu_code` = 'auth-calendar' LIMIT 1);

-- 按钮节点（menu_type=3，操作码 = auth:calendar:manage，新增/修改/删除共用 manage 二分）
INSERT IGNORE INTO `sys_menu`
    (`parent_id`, `menu_name`, `menu_code`, `path`, `component`, `icon`, `menu_type`, `sort`, `visible`, `status`, `perms`)
VALUES
    (@cal_page_id, '节假日维护', 'auth-calendar-manage', NULL, NULL, NULL, 3, 1, 1, 1, 'auth:calendar:manage');

-- admin 双轨挂载：sys_role_permission 已有 admin → 两码，sys_role_menu 补齐对应菜单
SET @cal_btn_id = (SELECT `id` FROM `sys_menu` WHERE `menu_code` = 'auth-calendar-manage' LIMIT 1);
INSERT IGNORE INTO `sys_role_menu` (`role_code`, `menu_id`)
VALUES ('admin', @cal_page_id), ('admin', @cal_btn_id);

-- 节日类别列（2026-12-03；存量库执行，新库跑上方 CREATE TABLE 已含）
ALTER TABLE `sys_holiday`
    ADD COLUMN `holiday_kind` tinyint NOT NULL DEFAULT 1 COMMENT '节日类别 1-国家法定 2-部分公民 3-地方/企业' AFTER `holiday_type`;
-- =========================================================================
-- 操作日志审计（2026-12-06 补齐展示层：表由 big-web-common OperationLogAspect 落库，
-- 数据此前已积累，本段补 建表种子（新库）+ 权限码 + 菜单双轨 + admin 绑定）
-- =========================================================================

-- 1. 建表种子（对齐线上真实库结构；存量库已存在则 IGNORE 无效化——CREATE TABLE IF NOT EXISTS）
CREATE TABLE IF NOT EXISTS `operation_log` (
    `id` bigint NOT NULL AUTO_INCREMENT,
    `request_method` varchar(16) DEFAULT NULL COMMENT '请求方法 GET/POST/PUT/DELETE',
    `request_uri` varchar(512) DEFAULT NULL COMMENT '请求 URI',
    `client_ip` varchar(64) DEFAULT NULL COMMENT '客户端 IP',
    `client_id` varchar(128) DEFAULT NULL COMMENT '客户端标识 X-Client-Id',
    `user_id` varchar(128) DEFAULT NULL COMMENT '用户标识 X-User-Id',
    `request_params` text COMMENT '请求参数 JSON',
    `request_headers` varchar(512) DEFAULT NULL COMMENT '请求头摘要 JSON',
    `response_status` varchar(16) DEFAULT NULL COMMENT '响应状态 SUCCESS/FAIL/ERROR',
    `response_code` varchar(32) DEFAULT NULL COMMENT '响应码',
    `response_data` text COMMENT '响应数据 JSON（截断存储）',
    `error_message` varchar(512) DEFAULT NULL COMMENT '异常信息',
    `module` varchar(128) DEFAULT NULL COMMENT '所属模块',
    `operation_type` varchar(32) DEFAULT NULL COMMENT '操作类型 QUERY/CREATE/UPDATE/DELETE',
    `description` varchar(512) DEFAULT NULL COMMENT '操作描述',
    `execution_time` bigint DEFAULT NULL COMMENT '执行耗时 (ms)',
    `trace_id` varchar(128) DEFAULT NULL COMMENT '链路追踪 ID X-Trace-Id',
    `request_from` varchar(64) DEFAULT NULL COMMENT '请求来源 X-Request-From',
    `api_version` varchar(32) DEFAULT NULL COMMENT 'API 版本 X-Api-Version',
    `service_name` varchar(64) DEFAULT NULL COMMENT '服务名称',
    `create_time` datetime DEFAULT NULL COMMENT '记录创建时间',
    PRIMARY KEY (`id`),
    KEY `idx_create_time` (`create_time`),
    KEY `idx_module` (`module`),
    KEY `idx_trace_id` (`trace_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='操作日志审计表';

-- 2. 权限码（只读二分：审计查询为 list 级，无删除入口——审计保轨迹）
INSERT IGNORE INTO `sys_permission` (`perm_code`, `perm_name`, `resource_type`, `module`, `parent_id`, `sort`, `status`)
VALUES
('auth:oplog:list', '操作日志查询', 1, 'auth', 0, 32, 1);

-- 3. admin 权限绑定
INSERT IGNORE INTO `sys_role_permission` (`role_code`, `perm_code`)
SELECT 'admin', `perm_code` FROM `sys_permission` WHERE `perm_code` = 'auth:oplog:list';

-- 4. 菜单双轨：页面节点挂「系统管理」(id=1) 下（操作日志为纯查询页面，无按钮节点）
INSERT IGNORE INTO `sys_menu`
    (`parent_id`, `menu_name`, `menu_code`, `path`, `component`, `icon`, `menu_type`, `sort`, `visible`, `status`, `perms`)
VALUES
    (1, '操作日志', 'auth-oplog', '/auth/oplog', 'auth/OpLogList', 'Memo', 2, 72, 1, 1, 'auth:oplog:list');

SET @oplog_page_id = (SELECT `id` FROM `sys_menu` WHERE `menu_code` = 'auth-oplog' LIMIT 1);
INSERT IGNORE INTO `sys_role_menu` (`role_code`, `menu_id`)
VALUES ('admin', @oplog_page_id);
-- =========================================================================
-- 岗位管理（2026-12-06）：行政岗位维度，与角色（权限集合）、部门（组织树）正交。
-- 用户-岗位关联 post_code 对齐 sys_user_role 的 code 关联惯例。
-- =========================================================================

-- 1. 建表种子（存量库幂等）
CREATE TABLE IF NOT EXISTS `sys_post` (
    `id` bigint NOT NULL AUTO_INCREMENT,
    `post_code` varchar(64) NOT NULL COMMENT '岗位编码，唯一',
    `post_name` varchar(64) NOT NULL COMMENT '岗位名称',
    `sort` int DEFAULT 0 COMMENT '排序',
    `status` tinyint DEFAULT 1 COMMENT '0-禁用 1-启用',
    `remark` varchar(256) DEFAULT NULL COMMENT '备注',
    `create_time` datetime DEFAULT NULL,
    `update_time` datetime DEFAULT NULL,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_post_code` (`post_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='岗位表';

CREATE TABLE IF NOT EXISTS `sys_user_post` (
    `user_id` bigint NOT NULL COMMENT '用户 ID',
    `post_code` varchar(64) NOT NULL COMMENT '岗位编码（对齐 sys_user_role 关联惯例）',
    PRIMARY KEY (`user_id`, `post_code`),
    KEY `idx_post_code` (`post_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='用户-岗位关联';

-- 2. 岗位种子数据
INSERT IGNORE INTO `sys_post` (`post_code`, `post_name`, `sort`, `status`, `remark`, `create_time`, `update_time`)
VALUES
    ('ceo', '总经理', 1, 1, '行政岗位种子', NOW(), NOW()),
    ('tech-lead', '技术经理', 2, 1, '行政岗位种子', NOW(), NOW()),
    ('dev', '开发工程师', 3, 1, '行政岗位种子', NOW(), NOW()),
    ('qa', '测试工程师', 4, 1, '行政岗位种子', NOW(), NOW());

-- 3. 权限码（标准 list/create/update/delete 四分）
INSERT IGNORE INTO `sys_permission` (`perm_code`, `perm_name`, `resource_type`, `module`, `parent_id`, `sort`, `status`)
VALUES
('auth:post:list',   '岗位列表', 1, 'auth', 0, 33, 1),
('auth:post:create', '新增岗位', 1, 'auth', 0, 34, 1),
('auth:post:update', '编辑岗位', 1, 'auth', 0, 35, 1),
('auth:post:delete', '删除岗位', 1, 'auth', 0, 36, 1);

-- 4. admin 权限绑定
INSERT IGNORE INTO `sys_role_permission` (`role_code`, `perm_code`)
SELECT 'admin', `perm_code` FROM `sys_permission` WHERE `perm_code` LIKE 'auth:post%';

-- 5. 菜单双轨：页面节点挂「系统管理」(id=1) 下（岗位为纯 CRUD，无独立按钮节点——
--    操作按钮按权限码前端控制，与部门管理同模式）
INSERT IGNORE INTO `sys_menu`
    (`parent_id`, `menu_name`, `menu_code`, `path`, `component`, `icon`, `menu_type`, `sort`, `visible`, `status`, `perms`)
VALUES
    (1, '岗位管理', 'auth-post', '/auth/post', 'auth/PostList', 'Suitcase', 2, 73, 1, 1, 'auth:post:list');

SET @post_page_id = (SELECT `id` FROM `sys_menu` WHERE `menu_code` = 'auth-post' LIMIT 1);
INSERT IGNORE INTO `sys_role_menu` (`role_code`, `menu_id`)
VALUES ('admin', @post_page_id);
-- =========================================================================
-- 文件上传（2026-12-08）：big-web-common 分片上传端点（/file/**）权限码与菜单。
-- 建表脚本见 big-web-common/src/main/resources/sql/file_upload.sql。
-- 权限二分：list（查询/下载）+ create（上传/删除），admin 双轨绑定。
-- =========================================================================
INSERT IGNORE INTO `sys_permission` (`perm_code`, `perm_name`, `resource_type`, `module`, `parent_id`, `sort`, `status`)
VALUES
('file:upload:list',   '文件查看与下载', 1, 'file', 0, 37, 1),
('file:upload:create', '文件上传与删除', 1, 'file', 0, 38, 1);

INSERT IGNORE INTO `sys_role_permission` (`role_code`, `perm_code`)
SELECT 'admin', `perm_code` FROM `sys_permission` WHERE `perm_code` LIKE 'file:upload%';

INSERT IGNORE INTO `sys_menu`
    (`parent_id`, `menu_name`, `menu_code`, `path`, `component`, `icon`, `menu_type`, `sort`, `visible`, `status`, `perms`)
VALUES
    (1, '文件上传', 'auth-file-upload', '/auth/file-upload', 'auth/FileUpload', 'Upload', 2, 74, 1, 1, 'file:upload:list');

SET @file_page_id = (SELECT `id` FROM `sys_menu` WHERE `menu_code` = 'auth-file-upload' LIMIT 1);
INSERT IGNORE INTO `sys_role_menu` (`role_code`, `menu_id`)
VALUES ('admin', @file_page_id);
-- =========================================================================