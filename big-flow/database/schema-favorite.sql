-- ============================================
-- 流程收藏功能数据库建表脚本
-- 创建时间：2026-06-11
-- ============================================

CREATE TABLE IF NOT EXISTS `flow_user_favorite` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `user_id` VARCHAR(50) NOT NULL COMMENT '用户ID',
  `flow_definition_id` BIGINT NOT NULL COMMENT '流程定义ID',
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '收藏时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_flow` (`user_id`, `flow_definition_id`),
  KEY `idx_user_id` (`user_id`),
  KEY `idx_flow_id` (`flow_definition_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户流程收藏表';

SELECT '流程收藏表创建成功' AS result;
