-- =============================================
-- web-flow P3 功能补丁 SQL
-- 修复：flow_sla_config / flow_approval_template 表缺失
-- 修复：新增端点权限记录缺失
-- 执行方式：在 flowable 数据库中执行本脚本
-- =============================================

USE flowable;

-- 1. 审批意见模板表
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

-- 2. SLA配置表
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

-- 3. 操作日志表（如尚未创建）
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

-- 3.1 如果表已存在，追加操作人字段（忽略报错即可）
ALTER TABLE flow_operation_log ADD COLUMN IF NOT EXISTS operator_id VARCHAR(50) COMMENT '操作人ID' AFTER id;
ALTER TABLE flow_operation_log ADD COLUMN IF NOT EXISTS operator_name VARCHAR(100) COMMENT '操作人名称' AFTER operator_id;

-- 4. 补充权限记录
INSERT INTO `flow_permission` (`perm_code`, `perm_name`, `module`) VALUES
    ('flow:template:list',       '查看审批模板',   'template'),
    ('flow:template:create',     '创建审批模板',   'template'),
    ('flow:template:update',     '修改审批模板',   'template'),
    ('flow:template:delete',     '删除审批模板',   'template'),
    ('flow:sla:list',            '查看SLA配置',   'sla'),
    ('flow:sla:create',          '创建SLA配置',   'sla'),
    ('flow:sla:update',          '修改SLA配置',   'sla'),
    ('flow:sla:delete',          '删除SLA配置',   'sla'),
    ('flow:sla:check',           '执行SLA检查',   'sla'),
    ('flow:log:list',            '查看操作日志',   'log'),
    ('flow:log:clean',           '清理操作日志',   'log')
ON DUPLICATE KEY UPDATE perm_name = VALUES(perm_name);

-- 5. 管理员自动拥有全部新权限（已有 SELECT 语句覆盖）
INSERT INTO `flow_role_permission` (`role_code`, `perm_code`)
SELECT 'flow_admin', perm_code FROM `flow_permission`
WHERE perm_code LIKE 'flow:template:%' OR perm_code LIKE 'flow:sla:%' OR perm_code LIKE 'flow:log:%'
ON DUPLICATE KEY UPDATE perm_code = VALUES(perm_code);

-- 6. 流程设计员补充权限
INSERT INTO `flow_role_permission` (`role_code`, `perm_code`) VALUES
    ('flow_designer', 'flow:template:list'),
    ('flow_designer', 'flow:template:create'),
    ('flow_designer', 'flow:template:update'),
    ('flow_designer', 'flow:sla:list'),
    ('flow_designer', 'flow:sla:create'),
    ('flow_designer', 'flow:sla:update'),
    ('flow_designer', 'flow:log:list')
ON DUPLICATE KEY UPDATE perm_code = VALUES(perm_code);
