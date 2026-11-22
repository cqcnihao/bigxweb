-- ============================================
-- web-flow 候选组管理数据库脚本
-- 创建时间：2026-06-11
-- 说明：支持流程任务的候选组功能
-- ============================================

-- 1. 创建候选组表
CREATE TABLE IF NOT EXISTS `flow_candidate_group` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `group_code` VARCHAR(50) NOT NULL COMMENT '组编码（唯一）',
  `group_name` VARCHAR(100) NOT NULL COMMENT '组名称',
  `description` VARCHAR(500) DEFAULT NULL COMMENT '组描述',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '状态：0-禁用，1-启用',
  `create_by` BIGINT DEFAULT NULL COMMENT '创建人ID',
  `create_by_name` VARCHAR(50) DEFAULT NULL COMMENT '创建人姓名',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_by` BIGINT DEFAULT NULL COMMENT '更新人ID',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_group_code` (`group_code`),
  KEY `idx_status` (`status`),
  KEY `idx_create_time` (`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='流程候选组';

-- 2. 创建候选组成员表
CREATE TABLE IF NOT EXISTS `flow_candidate_group_member` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `group_id` BIGINT NOT NULL COMMENT '组ID',
  `user_id` VARCHAR(50) NOT NULL COMMENT '用户ID',
  `user_name` VARCHAR(50) DEFAULT NULL COMMENT '用户姓名',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '状态：0-禁用，1-启用',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_group_user` (`group_id`, `user_id`),
  KEY `idx_user_id` (`user_id`),
  KEY `idx_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='流程候选组成员';

-- 3. 插入示例数据（可选）
INSERT INTO `flow_candidate_group` (`group_code`, `group_name`, `description`, `status`, `create_by`, `create_by_name`, `remark`) VALUES
('DEPT_MANAGER', '部门经理组', '负责各部门审批的经理', 1, 1, '系统管理员', '默认候选组'),
('FINANCE_APPROVER', '财务审批组', '负责财务相关审批', 1, 1, '系统管理员', '默认候选组'),
('HR_APPROVER', '人事审批组', '负责人事相关审批', 1, 1, '系统管理员', '默认候选组');

-- 4. 验证表创建
SELECT 'flow_candidate_group' AS table_name, COUNT(*) AS record_count FROM flow_candidate_group
UNION ALL
SELECT 'flow_candidate_group_member' AS table_name, COUNT(*) AS record_count FROM flow_candidate_group_member;
