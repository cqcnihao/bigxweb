-- ============================================
-- Webhook 功能数据库建表脚本
-- 创建时间：2026-06-11
-- 说明：支持外部系统集成和事件通知
-- ============================================

-- 1. Webhook配置表
-- ============================================
CREATE TABLE IF NOT EXISTS `flow_webhook` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `name` VARCHAR(200) NOT NULL COMMENT 'Webhook名称',
  `url` VARCHAR(500) NOT NULL COMMENT 'Webhook URL',
  `events` VARCHAR(500) DEFAULT NULL COMMENT '事件类型（逗号分隔）',
  `method` VARCHAR(10) DEFAULT 'POST' COMMENT '请求方法',
  `auth_type` VARCHAR(20) DEFAULT 'none' COMMENT '认证类型',
  `auth_credentials` TEXT DEFAULT NULL COMMENT '认证凭据（加密存储）',
  `headers` TEXT DEFAULT NULL COMMENT '自定义请求头（JSON格式）',
  `timeout` INT DEFAULT 30 COMMENT '超时时间（秒）',
  `retry_count` INT DEFAULT 3 COMMENT '重试次数',
  `status` TINYINT DEFAULT 1 COMMENT '状态（1-启用，0-禁用）',
  `description` TEXT DEFAULT NULL COMMENT '描述',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建人ID',
  `create_by_name` VARCHAR(100) DEFAULT NULL COMMENT '创建人姓名',
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `remark` TEXT DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`id`),
  KEY `idx_status` (`status`),
  KEY `idx_create_time` (`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='Webhook配置表';

-- 2. Webhook触发日志表
-- ============================================
CREATE TABLE IF NOT EXISTS `flow_webhook_log` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `webhook_id` BIGINT NOT NULL COMMENT 'Webhook ID',
  `event_type` VARCHAR(100) NOT NULL COMMENT '事件类型',
  `request_data` TEXT DEFAULT NULL COMMENT '请求数据（JSON）',
  `response_code` INT DEFAULT NULL COMMENT '响应状态码',
  `response_data` TEXT DEFAULT NULL COMMENT '响应数据',
  `duration` BIGINT DEFAULT NULL COMMENT '耗时（毫秒）',
  `status` VARCHAR(20) DEFAULT NULL COMMENT '状态（success/failed）',
  `error_message` TEXT DEFAULT NULL COMMENT '错误信息',
  `retry_count` INT DEFAULT 0 COMMENT '重试次数',
  `trigger_time` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '触发时间',
  `remark` TEXT DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`id`),
  KEY `idx_webhook_id` (`webhook_id`),
  KEY `idx_event_type` (`event_type`),
  KEY `idx_trigger_time` (`trigger_time`),
  KEY `idx_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='Webhook触发日志表';

-- 3. 插入示例数据
-- ============================================
INSERT INTO `flow_webhook` (`name`, `url`, `events`, `method`, `auth_type`, `timeout`, `retry_count`, `status`, `description`) VALUES
('ERP系统集成', 'https://erp.example.com/api/webhook', 'process.start,process.end', 'POST', 'bearer', 30, 3, 1, '当流程启动或结束时通知ERP系统'),
('CRM客户同步', 'https://crm.example.com/webhook/customer', 'approval.approve', 'POST', 'basic', 30, 3, 1, '当审批通过时同步客户信息到CRM'),
('钉钉通知', 'https://oapi.dingtalk.com/robot/send', 'task.create,task.complete', 'POST', 'none', 10, 2, 1, '任务创建和完成时发送钉钉通知');

-- 4. 验证表创建
-- ============================================
SELECT 'Webhook表创建成功' AS result;
SHOW TABLES LIKE 'flow_webhook%';
