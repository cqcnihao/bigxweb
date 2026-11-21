-- =========================================================================
-- 业务模块数据库建表脚本（big-business）
-- 数据库: cqc_db / MySQL 8+ / utf8mb4_unicode_ci / InnoDB
--
-- 权限模型集成:
--   数据级: dept_id 列 → DataScopeInterceptor（DEPT_ID / CUSTOM 模式）
--   多租户: tenant_id 列 → TenantLineHandler（待实现，预留）
--   审计:   create_by + sys_user.id 关联
-- =========================================================================

CREATE TABLE IF NOT EXISTS `biz_order` (
    `id`            bigint        NOT NULL AUTO_INCREMENT,
    `order_no`      varchar(64)   NOT NULL COMMENT '订单编号',
    `customer_name` varchar(128)  NOT NULL COMMENT '客户名称',
    `total_amount`  decimal(18,2) DEFAULT '0.00' COMMENT '订单总金额',
    `item_count`    int           DEFAULT '0' COMMENT '商品数量',
    `remark`        varchar(1024) DEFAULT NULL COMMENT '备注',
    `status`        tinyint       DEFAULT '0' COMMENT '0-草稿待确认 1-已生效 2-修改待确认 3-删除待确认',
    `pending_data`  text          COMMENT '待确认变更快照（JSON），确认后应用并清空',
    `dept_id`       bigint        DEFAULT NULL COMMENT '所属部门（数据权限）',
    `tenant_id`     varchar(32)   DEFAULT NULL COMMENT '所属租户（多租户）',
    `create_by`     bigint        DEFAULT NULL COMMENT '创建人用户ID',
    `create_time`   datetime      DEFAULT CURRENT_TIMESTAMP,
    `update_time`   datetime      DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    `deleted`       tinyint       DEFAULT '0' COMMENT '逻辑删除: 0-未删除 1-已删除',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_order_no` (`order_no`),
    KEY `idx_dept_id` (`dept_id`),
    KEY `idx_tenant_id` (`tenant_id`),
    KEY `idx_create_by` (`create_by`),
    KEY `idx_status` (`status`),
    KEY `idx_create_time` (`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='订单表';

CREATE TABLE IF NOT EXISTS `biz_product` (
    `id`            bigint        NOT NULL AUTO_INCREMENT,
    `product_name`  varchar(128)  NOT NULL COMMENT '产品名称',
    `product_code`  varchar(64)   NOT NULL COMMENT '产品编码',
    `price`         decimal(18,2) DEFAULT '0.00' COMMENT '单价',
    `stock`         int           DEFAULT '0' COMMENT '库存',
    `category`      varchar(64)   DEFAULT NULL COMMENT '分类',
    `description`   varchar(1024) DEFAULT NULL COMMENT '描述',
    `status`        tinyint       NOT NULL DEFAULT '1' COMMENT '0-草稿待确认 1-已生效 2-修改待确认 3-删除待确认',
    `pending_data`  text          COMMENT '待确认变更快照（JSON），确认后应用并清空',
    `dept_id`       bigint        DEFAULT NULL COMMENT '所属部门（数据权限）',
    `tenant_id`     varchar(32)   DEFAULT NULL COMMENT '所属租户（多租户）',
    `create_by`     bigint        DEFAULT NULL COMMENT '创建人用户ID',
    `create_time`   datetime      DEFAULT CURRENT_TIMESTAMP,
    `update_time`   datetime      DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    `deleted`       tinyint       DEFAULT '0' COMMENT '逻辑删除: 0-未删除 1-已删除',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_product_code` (`product_code`),
    KEY `idx_dept_id` (`dept_id`),
    KEY `idx_tenant_id` (`tenant_id`),
    KEY `idx_create_by` (`create_by`),
    KEY `idx_status` (`status`),
    KEY `idx_category` (`category`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='产品表';

CREATE TABLE IF NOT EXISTS `biz_invoice` (
    `id`             bigint        NOT NULL AUTO_INCREMENT,
    `invoice_no`     varchar(64)   NOT NULL COMMENT '发票编号',
    `order_no`       varchar(64)   DEFAULT NULL COMMENT '关联订单号',
    `customer_name`  varchar(128)  NOT NULL COMMENT '客户名称',
    `invoice_amount` decimal(18,2) DEFAULT '0.00' COMMENT '开票金额（不含税）',
    `tax_rate`       decimal(5,2)  DEFAULT '0.00' COMMENT '税率',
    `tax_amount`     decimal(18,2) DEFAULT '0.00' COMMENT '税额',
    `total_amount`   decimal(18,2) DEFAULT '0.00' COMMENT '价税合计',
    `invoice_type`   varchar(32)   DEFAULT NULL COMMENT '发票类型: 增值税专用/普通/电子',
    `remark`         varchar(1024) DEFAULT NULL COMMENT '备注',
    `status`         tinyint       DEFAULT '0' COMMENT '0-草稿待确认 1-已生效 2-修改待确认 3-删除待确认',
    `pending_data`   text          COMMENT '待确认变更快照（JSON），确认后应用并清空',
    `dept_id`        bigint        DEFAULT NULL COMMENT '所属部门（数据权限）',
    `tenant_id`      varchar(32)   DEFAULT NULL COMMENT '所属租户（多租户）',
    `create_by`      bigint        DEFAULT NULL COMMENT '创建人用户ID',
    `create_time`    datetime      DEFAULT CURRENT_TIMESTAMP,
    `update_time`    datetime      DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    `deleted`        tinyint       DEFAULT '0' COMMENT '逻辑删除: 0-未删除 1-已删除',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_invoice_no` (`invoice_no`),
    KEY `idx_order_no` (`order_no`),
    KEY `idx_dept_id` (`dept_id`),
    KEY `idx_tenant_id` (`tenant_id`),
    KEY `idx_create_by` (`create_by`),
    KEY `idx_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='发票表';