-- 见 biz_order.sql（业务模块三张表集中定义）
-- 此文件保留用于单独执行发票表建表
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