-- ============================================
-- 自动升级功能数据库建表脚本
-- 创建时间：2026-06-11
-- 说明：支持超时任务自动升级到上级审批
-- ============================================

-- 1. 自动升级配置表
-- ============================================
CREATE TABLE IF NOT EXISTS `flow_escalation` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `rule_name` VARCHAR(200) NOT NULL COMMENT '规则名称',
  `process_definition_key` VARCHAR(100) DEFAULT NULL COMMENT '流程定义Key',
  `trigger_type` VARCHAR(20) DEFAULT 'timeout' COMMENT '触发条件类型',
  `timeout_minutes` INT DEFAULT 60 COMMENT '超时时间（分钟）',
  `escalation_level` TINYINT DEFAULT 1 COMMENT '升级级别',
  `target_user_id` VARCHAR(50) DEFAULT NULL COMMENT '升级目标用户ID',
  `target_role` VARCHAR(50) DEFAULT NULL COMMENT '升级目标角色',
  `notification_methods` VARCHAR(100) DEFAULT 'in_app' COMMENT '通知方式',
  `auto_transfer` TINYINT DEFAULT 1 COMMENT '是否自动转办',
  `status` TINYINT DEFAULT 1 COMMENT '状态（1-启用，0-禁用）',
  `priority` INT DEFAULT 1 COMMENT '优先级',
  `description` TEXT DEFAULT NULL COMMENT '描述',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建人ID',
  `create_by_name` VARCHAR(100) DEFAULT NULL COMMENT '创建人姓名',
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `remark` TEXT DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`id`),
  KEY `idx_status` (`status`),
  KEY `idx_process_key` (`process_definition_key`),
  KEY `idx_priority` (`priority`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='自动升级配置表';

-- 2. 自动升级日志表
-- ============================================
CREATE TABLE IF NOT EXISTS `flow_escalation_log` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `escalation_id` BIGINT NOT NULL COMMENT '升级规则ID',
  `task_id` VARCHAR(100) NOT NULL COMMENT '任务ID',
  `flow_instance_id` BIGINT DEFAULT NULL COMMENT '流程实例ID',
  `original_assignee` VARCHAR(50) DEFAULT NULL COMMENT '原办理人ID',
  `target_user_id` VARCHAR(50) DEFAULT NULL COMMENT '升级目标用户ID',
  `escalation_level` TINYINT DEFAULT 1 COMMENT '升级级别',
  `trigger_reason` VARCHAR(500) DEFAULT NULL COMMENT '触发原因',
  `status` VARCHAR(20) DEFAULT NULL COMMENT '状态',
  `error_message` TEXT DEFAULT NULL COMMENT '错误信息',
  `notification_status` VARCHAR(20) DEFAULT NULL COMMENT '通知发送状态',
  `trigger_time` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '触发时间',
  `remark` TEXT DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`id`),
  KEY `idx_escalation_id` (`escalation_id`),
  KEY `idx_task_id` (`task_id`),
  KEY `idx_trigger_time` (`trigger_time`),
  KEY `idx_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='自动升级日志表';

-- 3. 插入示例数据
-- ============================================
INSERT INTO `flow_escalation` (`rule_name`, `process_definition_key`, `timeout_minutes`, `escalation_level`, `target_role`, `notification_methods`, `auto_transfer`, `status`, `priority`, `description`) VALUES
('普通任务超时升级', NULL, 60, 1, 'supervisor', 'email,in_app', 1, 1, 1, '任务超过60分钟未处理，自动升级到主管'),
('紧急任务快速升级', NULL, 30, 2, 'manager', 'email,sms,in_app', 1, 1, 0, '紧急任务超过30分钟未处理，直接升级到经理'),
('财务审批超时升级', 'finance_approval', 120, 1, 'finance_manager', 'in_app', 1, 1, 2, '财务审批超过2小时未处理，升级到财务经理');

-- 4. 验证表创建
-- ============================================
SELECT '自动升级表创建成功' AS result;
SHOW TABLES LIKE 'flow_escalation%';
