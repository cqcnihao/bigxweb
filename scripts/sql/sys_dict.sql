-- =========================================================================
-- sys_dict —— 多语言字典表（MySQL 8+ / cqc_db）
--
-- 设计思路：
--   三表结构 —— 字典类型 + 字典数据 + 多语言翻译
--   翻译独立成表，新增语言零改表成本；默认中文 label 冗余在主表，
--   单语言查询走主表，多语言展示走 LEFT JOIN 翻译表。
--
--   sys_dict_type      字典类型（如：订单状态、性别、支付方式）
--   sys_dict_data      字典项   （如：待支付 / 已支付 / 已取消，含默认中文标签）
--   sys_dict_data_lang 多语言翻译（每个字典项可有多条翻译记录）
--
-- 语言码约定：遵循 IETF BCP 47（zh-CN / en-US / ja-JP），
--   全局唯一语言码由 sys_lang 维护（预留，后续可扩展为系统支持语言表）。
--
-- 幂等：可重复执行（CREATE TABLE IF NOT EXISTS + INSERT IGNORE）。
-- =========================================================================


-- -------------------------------------------------------------------------
-- 1. 字典类型表
-- -------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `sys_dict_type` (
    `id`            BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    `dict_code`     VARCHAR(64)     NOT NULL                COMMENT '字典类型编码（唯一），如 order_status / gender',
    `dict_name`     VARCHAR(128)    NOT NULL                COMMENT '字典类型名称（默认中文），如 订单状态 / 性别',
    `remark`        VARCHAR(255)     DEFAULT NULL            COMMENT '备注说明',
    `sort`          INT             NOT NULL DEFAULT 0      COMMENT '排序',
    `status`        TINYINT         NOT NULL DEFAULT 1      COMMENT '0-禁用 1-启用',
    `create_time`   DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `update_time`   DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_dict_code` (`dict_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='字典类型表';


-- -------------------------------------------------------------------------
-- 2. 字典数据表（含默认中文 label 冗余，方便单语言场景快速查询）
-- -------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `sys_dict_data` (
    `id`            BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    `dict_code`     VARCHAR(64)     NOT NULL                COMMENT '所属字典类型编码（关联 sys_dict_type.dict_code）',
    `item_code`     VARCHAR(64)     NOT NULL                COMMENT '字典项编码（类型内唯一），如 pending / paid',
    `item_value`    VARCHAR(255)    NOT NULL                COMMENT '字典项值（业务实际使用值），如 0 / 1 / PENDING',
    `label`         VARCHAR(255)    NOT NULL                COMMENT '默认中文标签（冗余存储，单语言场景直接取）',
    `icon`          VARCHAR(128)     DEFAULT NULL            COMMENT '前端显示图标（预留）',
    `color`         VARCHAR(32)      DEFAULT NULL            COMMENT '前端标签颜色，如 #FF5722',
    `remark`        VARCHAR(255)     DEFAULT NULL            COMMENT '备注',
    `sort`          INT             NOT NULL DEFAULT 0      COMMENT '排序（同 dict_code 内排序）',
    `status`        TINYINT         NOT NULL DEFAULT 1      COMMENT '0-禁用 1-启用',
    `create_time`   DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `update_time`   DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_dict_item_code` (`dict_code`, `item_code`),
    KEY `idx_dict_code` (`dict_code`),
    KEY `idx_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='字典数据表';


-- -------------------------------------------------------------------------
-- 3. 多语言翻译表（每个字典项可对应多条翻译记录）
-- -------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `sys_dict_data_lang` (
    `id`            BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    `data_id`       BIGINT UNSIGNED NOT NULL                COMMENT '字典数据 ID（关联 sys_dict_data.id）',
    `lang_code`     VARCHAR(16)     NOT NULL                COMMENT '语言码，如 zh-CN / en-US / ja-JP',
    `label`         VARCHAR(255)    NOT NULL                COMMENT '该语言下的显示标签',
    `create_time`   DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `update_time`   DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_data_lang` (`data_id`, `lang_code`),
    KEY `idx_lang_code` (`lang_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='字典数据多语言翻译表';


-- =========================================================================
-- 种子数据：几个常用字典类型（含中英日三语）
-- =========================================================================

INSERT IGNORE INTO `sys_dict_type` (`dict_code`, `dict_name`, `remark`, `sort`, `status`) VALUES
('order_status', '订单状态',  '业务-订单状态流转', 10, 1),
('gender',       '性别',      '通用-性别选项',     20, 1),
('payment_type', '支付方式',  '业务-支付渠道',     30, 1),
('yes_no',       '是否',      '通用-布尔选项',     40, 1);

INSERT IGNORE INTO `sys_dict_data` (`dict_code`, `item_code`, `item_value`, `label`, `sort`, `status`) VALUES
('order_status', 'pending',   '0', '待支付',   1, 1),
('order_status', 'paid',      '1', '已支付',   2, 1),
('order_status', 'shipped',   '2', '已发货',   3, 1),
('order_status', 'completed', '3', '已完成',   4, 1),
('order_status', 'cancelled', '9', '已取消',   5, 1),
('gender',       'unknown',   '0', '未知',     1, 1),
('gender',       'male',      '1', '男',       2, 1),
('gender',       'female',    '2', '女',       3, 1),
('payment_type', 'alipay',    '1', '支付宝',   1, 1),
('payment_type', 'wechat',    '2', '微信支付', 2, 1),
('payment_type', 'card',      '3', '银行卡',   3, 1),
('yes_no',       'yes',       '1', '是',       1, 1),
('yes_no',       'no',        '0', '否',       2, 1);

-- 英文翻译
INSERT IGNORE INTO `sys_dict_data_lang` (`data_id`, `lang_code`, `label`)
SELECT d.id, 'en-US',
       CASE d.item_code
           WHEN 'pending'   THEN 'Pending'
           WHEN 'paid'      THEN 'Paid'
           WHEN 'shipped'   THEN 'Shipped'
           WHEN 'completed' THEN 'Completed'
           WHEN 'cancelled' THEN 'Cancelled'
           WHEN 'unknown'   THEN 'Unknown'
           WHEN 'male'      THEN 'Male'
           WHEN 'female'    THEN 'Female'
           WHEN 'alipay'    THEN 'Alipay'
           WHEN 'wechat'    THEN 'WeChat Pay'
           WHEN 'card'      THEN 'Bank Card'
           WHEN 'yes'       THEN 'Yes'
           WHEN 'no'        THEN 'No'
       END
FROM `sys_dict_data` d
WHERE d.dict_code IN ('order_status', 'gender', 'payment_type', 'yes_no');

-- 日文翻译
INSERT IGNORE INTO `sys_dict_data_lang` (`data_id`, `lang_code`, `label`)
SELECT d.id, 'ja-JP',
       CASE d.item_code
           WHEN 'pending'   THEN '未払い'
           WHEN 'paid'      THEN '支払済み'
           WHEN 'shipped'   THEN '発送済み'
           WHEN 'completed' THEN '完了'
           WHEN 'cancelled' THEN 'キャンセル'
           WHEN 'unknown'   THEN '不明'
           WHEN 'male'      THEN '男性'
           WHEN 'female'    THEN '女性'
           WHEN 'alipay'    THEN 'Alipay'
           WHEN 'wechat'    THEN 'WeChat Pay'
           WHEN 'card'      THEN '銀行カード'
           WHEN 'yes'       THEN 'はい'
           WHEN 'no'        THEN 'いいえ'
       END
FROM `sys_dict_data` d
WHERE d.dict_code IN ('order_status', 'gender', 'payment_type', 'yes_no');