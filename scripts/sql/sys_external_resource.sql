-- =========================================================================
-- 外来资源白名单登记表（MySQL 8+）
-- 数据库: cqc_db
--
-- 用途：登记第三方资源（如 db-scheduler-ui）在下游 sa-token 拦截器中的放行/鉴权规则。
-- 消费方：big-web-common 的 ExternalResourceRegistry（按 spring.application.name 过滤）。
--
-- auth_mode 两态（外来资源一律要求登录）：
--   LOGIN = 仅需登录
--   PERM  = 登录 + 指定权限（permission_code 必填）
-- 历史值 ANON 已下线：与"只有具备权限的人才能访问"冲突，读到按 LOGIN 处理。
--
-- 说明：脚本可重复执行。
-- =========================================================================
CREATE TABLE IF NOT EXISTS sys_external_resource (
    id              BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
    resource_code   VARCHAR(64)   NOT NULL COMMENT '唯一编码，如 db-scheduler-ui',
    resource_name   VARCHAR(128)  NOT NULL COMMENT '资源名称',
    target_service  VARCHAR(64)   NOT NULL COMMENT '归属服务(spring.application.name)；* = 所有服务',
    path_patterns   VARCHAR(1024) NOT NULL COMMENT 'Ant 路径，逗号分隔，如 /db-scheduler/**,/db-scheduler-api/**',
    auth_mode       VARCHAR(16)   NOT NULL DEFAULT 'LOGIN' COMMENT 'LOGIN=仅登录；PERM=登录+权限',
    permission_code VARCHAR(64)   DEFAULT NULL COMMENT '所需权限码；auth_mode=PERM 时必填',
    enabled         TINYINT       NOT NULL DEFAULT 1 COMMENT '1 启用 0 停用',
    remark          VARCHAR(255)  DEFAULT NULL,
    created_time    DATETIME      DEFAULT CURRENT_TIMESTAMP,
    updated_time    DATETIME      DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_resource_code (resource_code),
    KEY idx_service_enabled (target_service, enabled)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='外来资源白名单登记表';

-- db-scheduler-ui：SPA 不带 Authorization 头，由网关校验 Cookie 后注入 Authorization；
-- 下游要求登录 + quartz:log:list（与「执行日志」共用权限，与前端路由 meta.permission 一致）
INSERT INTO sys_external_resource
    (resource_code, resource_name, target_service, path_patterns, auth_mode, permission_code, enabled, remark)
VALUES
    ('db-scheduler-ui', 'db-scheduler 管理台', 'big-quartz',
     '/db-scheduler/**,/db-scheduler-api/**', 'PERM', 'quartz:log:list', 1,
     '网关注入 Authorization；下游校验登录 + quartz:log:list')
ON DUPLICATE KEY UPDATE
    resource_name   = VALUES(resource_name),
    target_service  = VALUES(target_service),
    path_patterns   = VALUES(path_patterns),
    auth_mode       = VALUES(auth_mode),
    permission_code = VALUES(permission_code),
    enabled         = VALUES(enabled),
    remark          = VALUES(remark);
