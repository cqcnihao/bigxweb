USE flowable;

-- 1. flow_task - 复合索引 + DESC 排序索引（init.sql 没有）
ALTER TABLE flow_task ADD INDEX IF NOT EXISTS idx_assignee_status (assignee, status);
ALTER TABLE flow_task ADD INDEX IF NOT EXISTS idx_instance_status (flow_instance_id, status);
ALTER TABLE flow_task ADD INDEX IF NOT EXISTS idx_create_time_desc (create_time DESC);
ALTER TABLE flow_task ADD INDEX IF NOT EXISTS idx_candidate_users (candidate_users(100));
ALTER TABLE flow_task ADD INDEX IF NOT EXISTS idx_end_time_desc (end_time DESC);

-- 2. flow_instance - 复合索引 + DESC（idx_business_key init.sql 已有，跳过）
ALTER TABLE flow_instance ADD INDEX IF NOT EXISTS idx_start_user_status (start_user_id, status);
ALTER TABLE flow_instance ADD INDEX IF NOT EXISTS idx_definition_status (flow_definition_id, status);
ALTER TABLE flow_instance ADD INDEX IF NOT EXISTS idx_start_time_desc (start_time DESC);

-- 3. flow_approval - init.sql 已有 idx_flow_task_id/idx_assignee/idx_approval_time，跳过单字段
--   新增 approval_time DESC 版本
ALTER TABLE flow_approval ADD INDEX IF NOT EXISTS idx_approval_time_desc (approval_time DESC);

-- 4. flow_operation_log - init.sql 已有 idx_module/idx_type/idx_operate_time，跳过
--   新增复合/operator_id
ALTER TABLE flow_operation_log ADD INDEX IF NOT EXISTS idx_module_time (module, operate_time DESC);
ALTER TABLE flow_operation_log ADD INDEX IF NOT EXISTS idx_operator (operator_id);

-- 5. flow_notification (原 flow_notification_message) - init.sql 有 idx_receiver/idx_read_status/idx_send_time
ALTER TABLE flow_notification ADD INDEX IF NOT EXISTS idx_user_read (receiver_user_id, read_status, send_time DESC);
ALTER TABLE flow_notification ADD INDEX IF NOT EXISTS idx_user_unread (receiver_user_id, read_status);

-- 6. flow_sla_config - init.sql 已有 idx_flow_definition_id/idx_enabled
ALTER TABLE flow_sla_config ADD INDEX IF NOT EXISTS idx_definition (flow_definition_id, enabled);

-- 7. flow_version
ALTER TABLE flow_version ADD INDEX IF NOT EXISTS idx_definition_version (flow_definition_id, version_no DESC);

-- 8. flow_category
ALTER TABLE flow_category ADD INDEX IF NOT EXISTS idx_status_sort (status, sort);

-- 9. flow_form_definition
ALTER TABLE flow_form_definition ADD INDEX IF NOT EXISTS idx_definition (flow_definition_id, status);

-- 10. flow_attachment - init.sql 有 idx_flow_instance/idx_flow_task
ALTER TABLE flow_attachment ADD INDEX IF NOT EXISTS idx_instance (flow_instance_id, create_time DESC);

-- 11. flow_webhook_log
ALTER TABLE flow_webhook_log ADD INDEX IF NOT EXISTS idx_webhook_trigger (webhook_id, trigger_time DESC);

-- 12. flow_escalation_log
ALTER TABLE flow_escalation_log ADD INDEX IF NOT EXISTS idx_escalation_trigger (escalation_id, trigger_time DESC);

-- 13. flow_candidate_group_member - init.sql 有 uk_group_user/idx_user_id/idx_status
ALTER TABLE flow_candidate_group_member ADD INDEX IF NOT EXISTS idx_group_user (group_id, user_id);

-- 验证
SELECT 
    TABLE_NAME, INDEX_NAME, SEQ_IN_INDEX, COLUMN_NAME, CARDINALITY
FROM INFORMATION_SCHEMA.STATISTICS
WHERE TABLE_SCHEMA = 'flowable'
  AND TABLE_NAME LIKE 'flow_%'
ORDER BY TABLE_NAME, INDEX_NAME, SEQ_IN_INDEX;