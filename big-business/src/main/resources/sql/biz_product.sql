-- 见 biz_order.sql（业务模块三张表集中定义）
-- 此文件保留用于单独执行产品表建表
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