-- =========================================================================
-- 认证模块数据库建表脚本（big-auth）
-- 严格对齐线上真实库结构（基于 2026-11-18 schema dump）
-- 数据库: cqc_db / MySQL 8+ / utf8mb4 / InnoDB
-- =========================================================================

CREATE TABLE IF NOT EXISTS `sys_user` (
    `id`            bigint       NOT NULL AUTO_INCREMENT,
    `username`      varchar(64)  NOT NULL COMMENT '登录账号',
    `password`      varchar(128) NOT NULL COMMENT 'BCrypt 加密',
    `nickname`      varchar(64)  DEFAULT NULL COMMENT '显示昵称',
    `avatar`        varchar(256) DEFAULT NULL COMMENT '头像URL',
    `email`         varchar(128) DEFAULT NULL COMMENT '邮箱',
    `phone`         varchar(32)  DEFAULT NULL COMMENT '手机号',
    `dept_id`       bigint       DEFAULT NULL COMMENT '部门ID（预留）',
    `tenant_id`     varchar(32)  DEFAULT NULL COMMENT '租户ID（预留）',
    `status`        tinyint      DEFAULT '1' COMMENT '0-禁用 1-启用',
    `pwd_expire_time` datetime   DEFAULT NULL COMMENT '密码过期时间（预留）',
    `last_login_time` datetime   DEFAULT NULL COMMENT '最后登录时间',
    `last_login_ip` varchar(64)  DEFAULT NULL COMMENT '最后登录IP',
    `create_time`   datetime     DEFAULT CURRENT_TIMESTAMP,
    `update_time`   datetime     DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `username` (`username`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='系统用户表';

CREATE TABLE IF NOT EXISTS `sys_role` (
    `id`            bigint       NOT NULL AUTO_INCREMENT,
    `role_code`     varchar(64)  NOT NULL COMMENT '角色编码',
    `role_name`     varchar(128) NOT NULL COMMENT '角色显示名',
    `description`   varchar(256) DEFAULT NULL,
    `sort`          int          DEFAULT '0',
    `data_scope`    tinyint      DEFAULT '1' COMMENT '1-全部 2-本部门 3-本人（预留）',
    `status`        tinyint      DEFAULT '1' COMMENT '0-禁用 1-启用',
    `create_time`   datetime     DEFAULT CURRENT_TIMESTAMP,
    `update_time`   datetime     DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `role_code` (`role_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='系统角色表';

CREATE TABLE IF NOT EXISTS `sys_permission` (
    `id`            bigint       NOT NULL AUTO_INCREMENT,
    `perm_code`     varchar(128) NOT NULL COMMENT '权限编码，与 Controller @SaCheckPermission 严格对齐',
    `perm_name`     varchar(128) NOT NULL COMMENT '权限显示名',
    `resource_type` tinyint      DEFAULT '1' COMMENT '1-API权限 2-菜单权限 3-按钮权限',
    `module`        varchar(64)  DEFAULT NULL COMMENT '所属模块: auth/flow/vault/quartz/...',
    `parent_id`     bigint       DEFAULT '0' COMMENT '父权限ID（树形，预留）',
    `sort`          int          DEFAULT '0',
    `status`        tinyint      DEFAULT '1' COMMENT '0-禁用 1-启用',
    `create_time`   datetime     DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `perm_code` (`perm_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='系统权限表';

CREATE TABLE IF NOT EXISTS `sys_user_role` (
    `id`            bigint      NOT NULL AUTO_INCREMENT,
    `user_id`       bigint      NOT NULL,
    `role_code`     varchar(64) NOT NULL,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_user_role` (`user_id`, `role_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='用户角色中间表';

CREATE TABLE IF NOT EXISTS `sys_role_permission` (
    `id`            bigint       NOT NULL AUTO_INCREMENT,
    `role_code`     varchar(64)  NOT NULL,
    `perm_code`     varchar(128) NOT NULL,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_role_perm` (`role_code`, `perm_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='角色权限中间表';

CREATE TABLE IF NOT EXISTS `sys_menu` (
    `id`            bigint       NOT NULL AUTO_INCREMENT,
    `parent_id`     bigint       DEFAULT '0' COMMENT '父菜单ID，0为顶级',
    `menu_name`     varchar(128) NOT NULL COMMENT '菜单显示名',
    `menu_code`     varchar(64)  NOT NULL COMMENT '菜单编码',
    `path`          varchar(256) DEFAULT NULL COMMENT '前端路由路径',
    `component`     varchar(256) DEFAULT NULL COMMENT '前端组件路径',
    `icon`          varchar(64)  DEFAULT NULL COMMENT '菜单图标',
    `menu_type`     tinyint      DEFAULT '1' COMMENT '1-目录 2-菜单 3-按钮',
    `sort`          int          DEFAULT '0' COMMENT '排序',
    `visible`       tinyint      DEFAULT '1' COMMENT '0-隐藏 1-显示',
    `status`        tinyint      DEFAULT '1' COMMENT '0-禁用 1-启用',
    `perms`         varchar(128) DEFAULT NULL COMMENT '按钮关联的权限编码（resource_type=3时使用）',
    `create_time`   datetime     DEFAULT CURRENT_TIMESTAMP,
    `update_time`   datetime     DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `menu_code` (`menu_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='系统菜单表';

CREATE TABLE IF NOT EXISTS `sys_role_menu` (
    `id`            bigint       NOT NULL AUTO_INCREMENT,
    `role_code`     varchar(64)  NOT NULL,
    `menu_id`       bigint       NOT NULL,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_role_menu` (`role_code`, `menu_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='角色菜单中间表';

CREATE TABLE IF NOT EXISTS `sys_login_log` (
    `id`            bigint       NOT NULL AUTO_INCREMENT,
    `user_id`       bigint       DEFAULT NULL COMMENT '用户ID',
    `username`      varchar(64)  DEFAULT NULL COMMENT '登录账号',
    `login_status`  tinyint      NOT NULL COMMENT '1-成功 0-失败',
    `fail_reason`   varchar(256) DEFAULT NULL COMMENT '失败原因',
    `login_ip`      varchar(64)  DEFAULT NULL COMMENT '登录IP',
    `login_location` varchar(128) DEFAULT NULL COMMENT 'IP归属地（预留）',
    `user_agent`    varchar(512) DEFAULT NULL COMMENT '浏览器UA',
    `login_time`    datetime     DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='登录审计日志';

-- =========================================================================
-- 种子数据（admin 账号 + admin 角色 + 基础权限）
-- 密码: admin123 (BCrypt 散列)
-- =========================================================================

INSERT IGNORE INTO `sys_user` (`id`, `username`, `password`, `nickname`, `status`)
VALUES (1, 'admin', '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy', '超级管理员', 1);

INSERT IGNORE INTO `sys_role` (`id`, `role_code`, `role_name`, `description`, `sort`, `status`)
VALUES (1, 'admin', '超级管理员', '拥有系统全部权限', 1, 1);

INSERT IGNORE INTO `sys_user_role` (`user_id`, `role_code`) VALUES (1, 'admin');

INSERT IGNORE INTO `sys_permission` (`id`, `perm_code`, `perm_name`, `resource_type`, `module`, `sort`, `status`) VALUES
(1, 'auth:login', '登录', 1, 'auth', 1, 1),
(2, 'auth:logout', '登出', 1, 'auth', 2, 1),
(3, 'auth:user:list', '用户列表', 1, 'auth', 3, 1),
(4, 'auth:user:create', '创建用户', 1, 'auth', 4, 1),
(5, 'auth:user:update', '修改用户', 1, 'auth', 5, 1),
(6, 'auth:user:delete', '删除用户', 1, 'auth', 6, 1),
(7, 'auth:role:list', '角色列表', 1, 'auth', 7, 1),
(8, 'auth:role:create', '创建角色', 1, 'auth', 8, 1),
(9, 'auth:role:update', '修改角色', 1, 'auth', 9, 1),
(10, 'auth:role:delete', '删除角色', 1, 'auth', 10, 1),
(11, 'auth:perm:list', '权限列表', 1, 'auth', 11, 1),
(12, 'auth:menu:list', '菜单列表', 1, 'auth', 12, 1),
(13, 'auth:menu:create', '创建菜单', 1, 'auth', 13, 1),
(14, 'auth:menu:update', '修改菜单', 1, 'auth', 14, 1),
(15, 'auth:menu:delete', '删除菜单', 1, 'auth', 15, 1);

INSERT IGNORE INTO `sys_role_permission` (`role_code`, `perm_code`) VALUES
('admin', 'auth:login'), ('admin', 'auth:logout'),
('admin', 'auth:user:list'), ('admin', 'auth:user:create'), ('admin', 'auth:user:update'), ('admin', 'auth:user:delete'),
('admin', 'auth:role:list'), ('admin', 'auth:role:create'), ('admin', 'auth:role:update'), ('admin', 'auth:role:delete'),
('admin', 'auth:perm:list'),
('admin', 'auth:menu:list'), ('admin', 'auth:menu:create'), ('admin', 'auth:menu:update'), ('admin', 'auth:menu:delete');