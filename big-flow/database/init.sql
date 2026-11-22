-- 流程中心数据库初始化脚本
-- 创建时间：2026-06-02

-- 创建数据库
CREATE DATABASE IF NOT EXISTS flowable DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;

USE flowable;

-- 流程定义表
CREATE TABLE IF NOT EXISTS flow_definition (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    flow_code VARCHAR(100) NOT NULL COMMENT '流程编码（唯一）',
    flow_name VARCHAR(200) NOT NULL COMMENT '流程名称',
    category VARCHAR(100) COMMENT '流程分类',
    description TEXT COMMENT '流程描述',
    process_definition_id VARCHAR(100) COMMENT 'Flowable流程定义ID',
    process_definition_key VARCHAR(100) COMMENT '流程定义Key',
    version INT DEFAULT 1 COMMENT '流程版本',
    status TINYINT DEFAULT 0 COMMENT '状态：0-草稿，1-已发布，2-已停用',
    bpmn_file_path VARCHAR(500) COMMENT 'BPMN文件路径',
    icon_path VARCHAR(500) COMMENT '流程图标路径',
    create_by BIGINT COMMENT '创建人ID',
    create_by_name VARCHAR(50) COMMENT '创建人姓名',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_by BIGINT COMMENT '更新人ID',
    update_by_name VARCHAR(50) COMMENT '更新人姓名',
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted TINYINT DEFAULT 0 COMMENT '逻辑删除标识：0-未删除，1-已删除',
    PRIMARY KEY (id),
    UNIQUE KEY uk_flow_code (flow_code),
    KEY idx_category (category),
    KEY idx_status (status),
    KEY idx_create_time (create_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='流程定义表';

-- 流程实例表
CREATE TABLE IF NOT EXISTS flow_instance (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    flow_definition_id BIGINT NOT NULL COMMENT '流程定义ID',
    process_instance_id VARCHAR(100) NOT NULL COMMENT 'Flowable流程实例ID',
    business_key VARCHAR(200) COMMENT '业务主键',
    title VARCHAR(200) COMMENT '流程标题',
    start_user_id BIGINT COMMENT '发起人ID',
    start_user_name VARCHAR(50) COMMENT '发起人姓名',
    start_time DATETIME COMMENT '开始时间',
    end_time DATETIME COMMENT '结束时间',
    duration BIGINT COMMENT '流程耗时（毫秒）',
    status TINYINT DEFAULT 1 COMMENT '状态：0-已完成，1-进行中，2-已挂起，3-已终止',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted TINYINT DEFAULT 0 COMMENT '逻辑删除标识',
    archived TINYINT DEFAULT 0 COMMENT '归档标识：0-未归档，1-已归档',
    PRIMARY KEY (id),
    UNIQUE KEY uk_process_instance_id (process_instance_id),
    KEY idx_flow_definition_id (flow_definition_id),
    KEY idx_business_key (business_key),
    KEY idx_start_user_id (start_user_id),
    KEY idx_status (status),
    KEY idx_create_time (create_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='流程实例表';

-- 流程任务表
CREATE TABLE IF NOT EXISTS flow_task (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    flow_instance_id BIGINT NOT NULL COMMENT '流程实例ID',
    task_id VARCHAR(100) NOT NULL COMMENT 'Flowable任务ID',
    task_name VARCHAR(200) COMMENT '任务名称',
    task_key VARCHAR(100) COMMENT '任务Key',
    assignee VARCHAR(100) COMMENT '办理人',
    assignee_name VARCHAR(50) COMMENT '办理人姓名',
    candidate_users TEXT COMMENT '候选用户（逗号分隔）',
    candidate_groups TEXT COMMENT '候选组（逗号分隔）',
    claim_time DATETIME COMMENT '拾取时间',
    start_time DATETIME COMMENT '开始时间',
    end_time DATETIME COMMENT '结束时间',
    duration BIGINT COMMENT '任务耗时（毫秒）',
    status TINYINT DEFAULT 1 COMMENT '状态：0-已完成，1-待办理，2-已拾取，3-已转办',
    comment TEXT COMMENT '审批意见',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted TINYINT DEFAULT 0 COMMENT '逻辑删除标识',
    PRIMARY KEY (id),
    UNIQUE KEY uk_task_id (task_id, deleted),
    KEY idx_flow_instance_id (flow_instance_id),
    KEY idx_assignee (assignee),
    KEY idx_status (status),
    KEY idx_create_time (create_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='流程任务表';

-- 流程审批记录表
CREATE TABLE IF NOT EXISTS flow_approval (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    flow_task_id BIGINT NOT NULL COMMENT '流程任务ID',
    flow_instance_id BIGINT NOT NULL COMMENT '流程实例ID',
    task_name VARCHAR(200) COMMENT '任务名称',
    assignee VARCHAR(100) COMMENT '办理人',
    assignee_name VARCHAR(50) COMMENT '办理人姓名',
    action VARCHAR(50) COMMENT '操作：approve-同意，reject-拒绝，transfer-转办，delegate-委派',
    comment TEXT COMMENT '审批意见',
    attachment TEXT COMMENT '附件路径（逗号分隔）',
    approval_time DATETIME COMMENT '审批时间',
    duration BIGINT COMMENT '审批耗时（毫秒）',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    KEY idx_flow_task_id (flow_task_id),
    KEY idx_flow_instance_id (flow_instance_id),
    KEY idx_assignee (assignee),
    KEY idx_approval_time (approval_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='流程审批记录表';

-- 流程分类表
CREATE TABLE IF NOT EXISTS flow_category (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    category_code VARCHAR(100) NOT NULL COMMENT '分类编码',
    category_name VARCHAR(100) NOT NULL COMMENT '分类名称',
    description VARCHAR(500) COMMENT '分类描述',
    sort INT DEFAULT 0 COMMENT '排序',
    status TINYINT DEFAULT 1 COMMENT '状态：0-禁用，1-启用',
    create_by BIGINT COMMENT '创建人ID',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted TINYINT DEFAULT 0 COMMENT '逻辑删除标识',
    PRIMARY KEY (id),
    UNIQUE KEY uk_category_code (category_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='流程分类表';

-- 流程版本记录表
CREATE TABLE IF NOT EXISTS flow_version (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    flow_definition_id BIGINT NOT NULL COMMENT '流程定义ID',
    version_no INT NOT NULL COMMENT '版本号',
    description VARCHAR(500) COMMENT '版本描述',
    process_definition_id VARCHAR(100) COMMENT 'Flowable流程定义ID',
    bpmn_file_path VARCHAR(500) COMMENT 'BPMN文件路径',
    form_definition_id BIGINT COMMENT '表单定义ID',
    active TINYINT DEFAULT 0 COMMENT '是否当前激活版本：0-否，1-是',
    publish_by BIGINT COMMENT '发布人ID',
    publish_by_name VARCHAR(50) COMMENT '发布人姓名',
    publish_time DATETIME COMMENT '发布时间',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_def_version (flow_definition_id, version_no),
    KEY idx_flow_definition_id (flow_definition_id),
    KEY idx_version_no (version_no),
    KEY idx_active (active)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='流程版本记录表';

-- 流程表单定义表
CREATE TABLE IF NOT EXISTS flow_form_definition (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    form_code VARCHAR(100) NOT NULL COMMENT '表单编码（唯一）',
    form_name VARCHAR(200) NOT NULL COMMENT '表单名称',
    description TEXT COMMENT '表单描述',
    form_schema LONGTEXT COMMENT '表单JSON Schema（用于动态表单渲染）',
    flow_definition_id BIGINT COMMENT '关联流程定义ID',
    version INT DEFAULT 1 COMMENT '版本号',
    status TINYINT DEFAULT 0 COMMENT '状态：0-草稿，1-已发布，2-已停用',
    create_by BIGINT COMMENT '创建人ID',
    create_by_name VARCHAR(50) COMMENT '创建人姓名',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted TINYINT DEFAULT 0 COMMENT '逻辑删除标识',
    PRIMARY KEY (id),
    UNIQUE KEY uk_form_code (form_code),
    KEY idx_flow_definition_id (flow_definition_id),
    KEY idx_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='流程表单定义表';

-- 插入示例数据
INSERT INTO flow_category (category_code, category_name, description, sort, status) VALUES
('oa', 'OA办公', '日常办公审批流程', 1, 1),
('finance', '财务审批', '财务相关审批流程', 2, 1),
('hr', '人事管理', '人事相关审批流程', 3, 1),
('project', '项目管理', '项目相关审批流程', 4, 1);

-- 流程操作日志表
CREATE TABLE IF NOT EXISTS flow_operation_log (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    operator_id VARCHAR(50) COMMENT '操作人ID',
    operator_name VARCHAR(100) COMMENT '操作人名称',
    module VARCHAR(100) COMMENT '操作模块',
    type VARCHAR(50) COMMENT '操作类型',
    description VARCHAR(500) COMMENT '操作描述',
    request_uri VARCHAR(500) COMMENT '请求URI',
    request_method VARCHAR(10) COMMENT '请求方法',
    client_ip VARCHAR(50) COMMENT '客户端IP',
    request_params TEXT COMMENT '请求参数',
    status VARCHAR(20) COMMENT '操作状态(success/fail)',
    error_msg TEXT COMMENT '错误信息',
    duration BIGINT COMMENT '操作耗时(毫秒)',
    operate_time DATETIME COMMENT '操作时间',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    KEY idx_module (module),
    KEY idx_type (type),
    KEY idx_operate_time (operate_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='流程操作日志表';

-- 审批意见模板表
CREATE TABLE IF NOT EXISTS flow_approval_template (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    template_name VARCHAR(200) NOT NULL COMMENT '模板名称',
    content TEXT COMMENT '模板内容',
    category VARCHAR(50) COMMENT '模板分类：common-通用, approve-同意, reject-拒绝, transfer-转办',
    task_key VARCHAR(100) COMMENT '适用节点Key（为空表示通用）',
    sort_order INT DEFAULT 0 COMMENT '排序号',
    create_by BIGINT COMMENT '创建人ID',
    create_by_name VARCHAR(50) COMMENT '创建人姓名',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted TINYINT DEFAULT 0 COMMENT '逻辑删除标识：0-未删除，1-已删除',
    PRIMARY KEY (id),
    KEY idx_category (category),
    KEY idx_task_key (task_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='审批意见模板表';

-- SLA配置表
CREATE TABLE IF NOT EXISTS flow_sla_config (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    flow_definition_id BIGINT NOT NULL COMMENT '关联流程定义ID',
    task_key VARCHAR(100) COMMENT '关联节点Key（为空表示全流程SLA）',
    sla_name VARCHAR(200) NOT NULL COMMENT 'SLA名称',
    max_hours INT NOT NULL COMMENT '最大处理时长（小时）',
    warn_before_hours INT DEFAULT 0 COMMENT '预警提前时间（小时）',
    enabled TINYINT DEFAULT 1 COMMENT '是否启用：0-禁用，1-启用',
    notify_channels VARCHAR(255) COMMENT '通知方式：逗号分隔，如 email,sms,wechat',
    notify_users VARCHAR(500) COMMENT '通知接收人（用户ID列表，逗号分隔）',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    KEY idx_flow_definition_id (flow_definition_id),
    KEY idx_enabled (enabled)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='SLA配置表';

-- 流程附件表
CREATE TABLE IF NOT EXISTS flow_attachment (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    flow_instance_id BIGINT COMMENT '关联流程实例ID',
    flow_task_id BIGINT COMMENT '关联任务ID',
    file_name VARCHAR(255) NOT NULL COMMENT '文件名',
    file_type VARCHAR(100) COMMENT '文件类型(mime type)',
    file_size BIGINT COMMENT '文件大小(字节)',
    file_path VARCHAR(500) NOT NULL COMMENT '文件存储路径',
    uploader_id VARCHAR(50) COMMENT '上传者ID',
    uploader_name VARCHAR(100) COMMENT '上传者名称',
    remark VARCHAR(500) COMMENT '备注',
    download_count INT DEFAULT 0 COMMENT '下载次数',
    deleted TINYINT DEFAULT 0 COMMENT '逻辑删除: 0-正常, 1-删除',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    KEY idx_flow_instance (flow_instance_id),
    KEY idx_flow_task (flow_task_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='流程附件表';

-- 消息中心表（历史通知持久化）
CREATE TABLE IF NOT EXISTS flow_notification (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    receiver_user_id VARCHAR(50) NOT NULL COMMENT '接收人用户ID',
    title VARCHAR(200) NOT NULL COMMENT '通知标题',
    content TEXT COMMENT '通知内容',
    type VARCHAR(50) COMMENT '通知类型：timeout/urge/cc/approval/sla/system',
    flow_instance_id BIGINT COMMENT '关联流程实例ID',
    task_id VARCHAR(100) COMMENT '关联任务ID',
    link VARCHAR(500) COMMENT '跳转链接（前端路由）',
    read_status TINYINT DEFAULT 0 COMMENT '是否已读：0-未读，1-已读',
    send_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '发送时间',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    KEY idx_receiver (receiver_user_id),
    KEY idx_read_status (read_status),
    KEY idx_send_time (send_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='消息中心表';

-- Webhook配置表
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

-- Webhook触发日志表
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

-- 自动升级配置表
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

-- 自动升级日志表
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

-- 流程候选组表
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
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='流程候选组';

-- 流程候选组成员表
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
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='流程候选组成员';

-- 用户流程收藏表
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

-- =============================================
-- 权限相关表（配合 Sa-Token 鉴权使用）
-- =============================================

-- 流程角色表
CREATE TABLE IF NOT EXISTS `flow_role` (
    `id` BIGINT AUTO_INCREMENT PRIMARY KEY,
    `role_code` VARCHAR(50) NOT NULL COMMENT '角色编码',
    `role_name` VARCHAR(100) NOT NULL COMMENT '角色名称',
    `description` VARCHAR(255) COMMENT '描述',
    `status` TINYINT DEFAULT 1 COMMENT '状态: 0-禁用, 1-启用',
    `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP,
    `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY `uk_role_code` (`role_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='流程角色表';

-- 流程权限表
CREATE TABLE IF NOT EXISTS `flow_permission` (
    `id` BIGINT AUTO_INCREMENT PRIMARY KEY,
    `perm_code` VARCHAR(100) NOT NULL COMMENT '权限编码',
    `perm_name` VARCHAR(100) NOT NULL COMMENT '权限名称',
    `module` VARCHAR(50) COMMENT '所属模块',
    `description` VARCHAR(255) COMMENT '描述',
    `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY `uk_perm_code` (`perm_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='流程权限表';

-- 角色权限关联表
CREATE TABLE IF NOT EXISTS `flow_role_permission` (
    `id` BIGINT AUTO_INCREMENT PRIMARY KEY,
    `role_code` VARCHAR(50) NOT NULL COMMENT '角色编码',
    `perm_code` VARCHAR(100) NOT NULL COMMENT '权限编码',
    UNIQUE KEY `uk_role_perm` (`role_code`, `perm_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='角色权限关联表';

-- 用户角色关联表
CREATE TABLE IF NOT EXISTS `flow_user_role` (
    `id` BIGINT AUTO_INCREMENT PRIMARY KEY,
    `user_id` VARCHAR(50) NOT NULL COMMENT '用户ID',
    `role_code` VARCHAR(50) NOT NULL COMMENT '角色编码',
    UNIQUE KEY `uk_user_role` (`user_id`, `role_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户角色关联表';

-- 初始化角色
INSERT INTO `flow_role` (`role_code`, `role_name`, `description`) VALUES
    ('flow_admin',    '流程管理员', '流程中心超级管理员，拥有全部权限'),
    ('flow_designer', '流程设计员', '负责流程定义的设计与发布'),
    ('flow_auditor',  '审批人员',   '处理待审批任务'),
    ('flow_user',     '普通用户',   '可发起流程、查看自己的流程'),
    ('flow_viewer',   '流程查看员', '仅查看权限，无操作权限')
ON DUPLICATE KEY UPDATE role_name = VALUES(role_name);

-- 初始化权限（与 Controller @SaCheckPermission 严格对齐）
INSERT INTO `flow_permission` (`perm_code`, `perm_name`, `module`) VALUES
    ('flow:definition:list',     '查看流程定义',   'definition'),
    ('flow:definition:create',   '创建流程定义',   'definition'),
    ('flow:definition:update',   '修改流程定义',   'definition'),
    ('flow:definition:delete',   '删除流程定义',   'definition'),
    ('flow:definition:publish',  '发布流程定义',   'definition'),
    ('flow:definition:suspend',  '停用流程定义',   'definition'),
    ('flow:definition:resume',   '恢复流程定义',   'definition'),
    ('flow:instance:start',      '发起流程',       'instance'),
    ('flow:instance:list',       '查看流程实例',   'instance'),
    ('flow:instance:my',         '查看我的流程',   'instance'),
    ('flow:instance:terminate',  '终止流程',       'instance'),
    ('flow:instance:suspend',    '挂起流程',       'instance'),
    ('flow:instance:resume',     '恢复流程',       'instance'),
    ('flow:instance:diagram',    '查看流程图',     'instance'),
    ('flow:instance:approvals',  '查看审批记录',   'instance'),
    ('flow:instance:urge',       '催办流程',       'instance'),
    ('flow:instance:withdraw',   '撤回流程',       'instance'),
    ('flow:task:pending',        '查看待办任务',   'task'),
    ('flow:task:claimable',      '查看可拾取任务', 'task'),
    ('flow:task:completed',      '查看已办任务',   'task'),
    ('flow:task:list',           '查看任务列表',   'task'),
    ('flow:task:claim',          '拾取任务',       'task'),
    ('flow:task:unclaim',        '归还任务',       'task'),
    ('flow:task:complete',       '审批任务',       'task'),
    ('flow:task:transfer',       '转办任务',       'task'),
    ('flow:task:delegate',       '委派任务',       'task'),
    ('flow:task:reject',         '驳回任务',       'task'),
    ('flow:task:addSign',        '加签任务',       'task'),
    ('flow:task:cc',             '抄送/知会',      'task'),
    ('flow:category:create',     '创建流程分类',   'category'),
    ('flow:category:update',     '修改流程分类',   'category'),
    ('flow:category:delete',     '删除流程分类',   'category'),
    ('flow:form:create',         '创建表单',       'form'),
    ('flow:form:update',         '修改表单',       'form'),
    ('flow:form:publish',        '发布表单',       'form'),
    ('flow:form:delete',         '删除表单',       'form'),
    ('flow:statistics:dashboard','查看仪表板',     'statistics'),
    ('flow:statistics:timeout',  '查看超时任务',   'statistics'),
    ('flow:version:publish',       '发布版本',       'version'),
    ('flow:version:rollback',    '回滚版本',       'version'),
    ('flow:migration:manage',    '管理流程迁移',   'migration'),
    -- 审批模板
    ('flow:template:list',       '查看审批模板',   'template'),
    ('flow:template:create',     '创建审批模板',   'template'),
    ('flow:template:update',     '修改审批模板',   'template'),
    ('flow:template:delete',     '删除审批模板',   'template'),
    -- SLA配置
    ('flow:sla:list',            '查看SLA配置',   'sla'),
    ('flow:sla:create',          '创建SLA配置',   'sla'),
    ('flow:sla:update',          '修改SLA配置',   'sla'),
    ('flow:sla:delete',          '删除SLA配置',   'sla'),
    ('flow:sla:check',           '执行SLA检查',   'sla'),
    -- 操作日志
    ('flow:log:list',            '查看操作日志',   'log'),
    ('flow:log:clean',           '清理操作日志',   'log'),
    ('flow:log:stats',           '查看日志统计',   'log'),
    ('flow:log:export',          '导出操作日志',   'log'),
    -- 用户角色管理
    ('flow:role:assign',         '分配/取消角色',  'role'),
    ('flow:role:list',           '查看角色分配',   'role'),
    -- 数据一致性检查
    ('flow:consistency:check',   '触发一致性检查', 'consistency'),
    -- 附件管理
    ('flow:attachment:manage',   '管理流程附件',   'attachment'),
    -- 消息中心
    ('flow:notification:manage', '管理我的通知',   'notification'),
    -- Webhook 集成
    ('flow:webhook:list',        '查看Webhook列表', 'webhook'),
    ('flow:webhook:view',        '查看Webhook详情', 'webhook'),
    ('flow:webhook:create',      '创建Webhook',    'webhook'),
    ('flow:webhook:update',      '更新Webhook',    'webhook'),
    ('flow:webhook:delete',      '删除Webhook',    'webhook'),
    ('flow:webhook:test',        '测试Webhook',    'webhook'),
    ('flow:webhook:trigger',     '手动触发Webhook', 'webhook'),
    -- 自动升级
    ('flow:escalation:list',     '查看升级规则',   'escalation'),
    ('flow:escalation:view',     '查看升级规则详情', 'escalation'),
    ('flow:escalation:create',   '创建升级规则',   'escalation'),
    ('flow:escalation:update',   '更新升级规则',   'escalation'),
    ('flow:escalation:delete',   '删除升级规则',   'escalation'),
    ('flow:escalation:execute',  '执行升级检查',   'escalation'),
    -- 流程变量
    ('flow:variable:list',       '查看流程变量',   'variable'),
    ('flow:variable:set',        '设置流程变量',   'variable'),
    ('flow:variable:delete',     '删除流程变量',   'variable'),
    -- 权限管理
    ('flow:permission:manage',   '管理流程权限',   'permission'),
    -- 流程迁移扩展
    ('flow:migration:list',      '查看归档列表',   'migration'),
    ('flow:migration:restore',   '恢复归档实例',   'migration'),
    ('flow:migration:stats',     '查看归档统计',   'migration'),
    -- 候选组管理
    ('flow:candidate-group:list',          '查看候选组',     'candidate-group'),
    ('flow:candidate-group:create',        '创建候选组',     'candidate-group'),
    ('flow:candidate-group:update',        '更新候选组',     'candidate-group'),
    ('flow:candidate-group:delete',        '删除候选组',     'candidate-group'),
    ('flow:candidate-group:manage-members','管理候选组成员', 'candidate-group')
ON DUPLICATE KEY UPDATE perm_name = VALUES(perm_name);

-- 角色权限关联（管理员拥有全部权限）
INSERT INTO `flow_role_permission` (`role_code`, `perm_code`)
SELECT 'flow_admin', perm_code FROM `flow_permission`
ON DUPLICATE KEY UPDATE perm_code = VALUES(perm_code);

-- 流程设计员权限
INSERT INTO `flow_role_permission` (`role_code`, `perm_code`) VALUES
    ('flow_designer', 'flow:definition:list'),
    ('flow_designer', 'flow:definition:create'),
    ('flow_designer', 'flow:definition:update'),
    ('flow_designer', 'flow:definition:publish'),
    ('flow_designer', 'flow:definition:suspend'),
    ('flow_designer', 'flow:definition:resume'),
    ('flow_designer', 'flow:category:create'),
    ('flow_designer', 'flow:category:update'),
    ('flow_designer', 'flow:category:delete'),
    ('flow_designer', 'flow:form:create'),
    ('flow_designer', 'flow:form:update'),
    ('flow_designer', 'flow:form:publish'),
    ('flow_designer', 'flow:form:delete'),
    ('flow_designer', 'flow:instance:list'),
    ('flow_designer', 'flow:instance:diagram'),
    ('flow_designer', 'flow:instance:approvals'),
    ('flow_designer', 'flow:task:list'),
    ('flow_designer', 'flow:task:pending'),
    ('flow_designer', 'flow:task:completed'),
    ('flow_designer', 'flow:statistics:dashboard'),
    ('flow_designer', 'flow:version:publish'),
    ('flow_designer', 'flow:version:rollback'),
    ('flow_designer', 'flow:template:list'),
    ('flow_designer', 'flow:template:create'),
    ('flow_designer', 'flow:template:update'),
    ('flow_designer', 'flow:sla:list'),
    ('flow_designer', 'flow:sla:create'),
    ('flow_designer', 'flow:sla:update'),
    ('flow_designer', 'flow:log:list'),
    ('flow_designer', 'flow:log:stats'),
    ('flow_designer', 'flow:log:export'),
    ('flow_designer', 'flow:role:list'),
    ('flow_designer', 'flow:consistency:check'),
    ('flow_designer', 'flow:attachment:manage'),
    ('flow_designer', 'flow:notification:manage'),
    ('flow_designer', 'flow:webhook:list'),
    ('flow_designer', 'flow:webhook:view'),
    ('flow_designer', 'flow:escalation:list'),
    ('flow_designer', 'flow:escalation:view'),
    ('flow_designer', 'flow:variable:list'),
    ('flow_designer', 'flow:migration:list'),
    ('flow_designer', 'flow:migration:stats'),
    ('flow_designer', 'flow:candidate-group:list')
ON DUPLICATE KEY UPDATE perm_code = VALUES(perm_code);

-- 审批人员权限
INSERT INTO `flow_role_permission` (`role_code`, `perm_code`) VALUES
    ('flow_auditor', 'flow:task:pending'),
    ('flow_auditor', 'flow:task:claimable'),
    ('flow_auditor', 'flow:task:completed'),
    ('flow_auditor', 'flow:task:claim'),
    ('flow_auditor', 'flow:task:unclaim'),
    ('flow_auditor', 'flow:task:complete'),
    ('flow_auditor', 'flow:task:reject'),
    ('flow_auditor', 'flow:task:transfer'),
    ('flow_auditor', 'flow:task:delegate'),
    ('flow_auditor', 'flow:task:addSign'),
    ('flow_auditor', 'flow:task:cc'),
    ('flow_auditor', 'flow:task:list'),
    ('flow_auditor', 'flow:instance:list'),
    ('flow_auditor', 'flow:instance:my'),
    ('flow_auditor', 'flow:instance:diagram'),
    ('flow_auditor', 'flow:instance:approvals'),
    ('flow_auditor', 'flow:definition:list'),
    ('flow_auditor', 'flow:attachment:manage'),
    ('flow_auditor', 'flow:notification:manage')
ON DUPLICATE KEY UPDATE perm_code = VALUES(perm_code);

-- 普通用户权限
INSERT INTO `flow_role_permission` (`role_code`, `perm_code`) VALUES
    ('flow_user', 'flow:instance:start'),
    ('flow_user', 'flow:instance:withdraw'),
    ('flow_user', 'flow:instance:my'),
    ('flow_user', 'flow:instance:list'),
    ('flow_user', 'flow:instance:diagram'),
    ('flow_user', 'flow:instance:approvals'),
    ('flow_user', 'flow:instance:urge'),
    ('flow_user', 'flow:task:pending'),
    ('flow_user', 'flow:task:claimable'),
    ('flow_user', 'flow:task:completed'),
    ('flow_user', 'flow:task:claim'),
    ('flow_user', 'flow:task:unclaim'),
    ('flow_user', 'flow:task:list'),
    ('flow_user', 'flow:definition:list'),
    ('flow_user', 'flow:attachment:manage'),
    ('flow_user', 'flow:notification:manage')
ON DUPLICATE KEY UPDATE perm_code = VALUES(perm_code);

-- 流程查看员权限
INSERT INTO `flow_role_permission` (`role_code`, `perm_code`) VALUES
    ('flow_viewer', 'flow:definition:list'),
    ('flow_viewer', 'flow:instance:list'),
    ('flow_viewer', 'flow:instance:diagram'),
    ('flow_viewer', 'flow:instance:approvals'),
    ('flow_viewer', 'flow:task:list'),
    ('flow_viewer', 'flow:task:completed'),
    ('flow_viewer', 'flow:statistics:dashboard')
ON DUPLICATE KEY UPDATE perm_code = VALUES(perm_code);