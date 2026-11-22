-- =============================================
-- web-flow 权限数据初始化脚本
-- 配合 Sa-Token 鉴权使用，定义角色与权限映射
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
) COMMENT = '流程角色表';

-- 流程权限表
CREATE TABLE IF NOT EXISTS `flow_permission` (
    `id` BIGINT AUTO_INCREMENT PRIMARY KEY,
    `perm_code` VARCHAR(100) NOT NULL COMMENT '权限编码',
    `perm_name` VARCHAR(100) NOT NULL COMMENT '权限名称',
    `module` VARCHAR(50) COMMENT '所属模块',
    `description` VARCHAR(255) COMMENT '描述',
    `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY `uk_perm_code` (`perm_code`)
) COMMENT = '流程权限表';

-- 角色权限关联表
CREATE TABLE IF NOT EXISTS `flow_role_permission` (
    `id` BIGINT AUTO_INCREMENT PRIMARY KEY,
    `role_code` VARCHAR(50) NOT NULL COMMENT '角色编码',
    `perm_code` VARCHAR(100) NOT NULL COMMENT '权限编码',
    UNIQUE KEY `uk_role_perm` (`role_code`, `perm_code`)
) COMMENT = '角色权限关联表';

-- 用户角色关联表
CREATE TABLE IF NOT EXISTS `flow_user_role` (
    `id` BIGINT AUTO_INCREMENT PRIMARY KEY,
    `user_id` VARCHAR(50) NOT NULL COMMENT '用户ID',
    `role_code` VARCHAR(50) NOT NULL COMMENT '角色编码',
    UNIQUE KEY `uk_user_role` (`user_id`, `role_code`)
) COMMENT = '用户角色关联表';

-- =============================================
-- 初始化角色
-- =============================================
INSERT INTO `flow_role` (`role_code`, `role_name`, `description`) VALUES
    ('flow_admin',    '流程管理员', '流程中心超级管理员，拥有全部权限'),
    ('flow_designer', '流程设计员', '负责流程定义的设计与发布'),
    ('flow_auditor',  '审批人员',   '处理待审批任务'),
    ('flow_user',     '普通用户',   '可发起流程、查看自己的流程'),
    ('flow_viewer',   '流程查看员', '仅查看权限，无操作权限')
ON DUPLICATE KEY UPDATE role_name = VALUES(role_name);

-- =============================================
-- 初始化权限（与 Controller @SaCheckPermission 严格对齐）
-- =============================================
INSERT INTO `flow_permission` (`perm_code`, `perm_name`, `module`) VALUES
    -- 流程定义
    ('flow:definition:list',     '查看流程定义',   'definition'),
    ('flow:definition:create',   '创建流程定义',   'definition'),
    ('flow:definition:update',   '修改流程定义',   'definition'),
    ('flow:definition:delete',   '删除流程定义',   'definition'),
    ('flow:definition:publish',  '发布流程定义',   'definition'),
    ('flow:definition:suspend',  '停用流程定义',   'definition'),
    ('flow:definition:resume',   '恢复流程定义',   'definition'),
    -- 流程实例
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
    -- 流程任务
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
    -- 流程分类
    ('flow:category:create',     '创建流程分类',   'category'),
    ('flow:category:update',     '修改流程分类',   'category'),
    ('flow:category:delete',     '删除流程分类',   'category'),
    -- 表单设计
    ('flow:form:create',         '创建表单',       'form'),
    ('flow:form:update',         '修改表单',       'form'),
    ('flow:form:publish',        '发布表单',       'form'),
    ('flow:form:delete',         '删除表单',       'form'),
    -- 流程统计
    ('flow:statistics:dashboard','查看仪表板',     'statistics'),
    ('flow:statistics:timeout',  '查看超时任务',   'statistics'),
    -- 流程版本
    ('flow:version:publish',     '发布版本',       'version'),
    ('flow:version:rollback',    '回滚版本',       'version'),
    -- 流程迁移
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
    -- 用户角色管理
    ('flow:role:assign',         '分配/取消角色',  'role'),
    ('flow:role:list',           '查看角色分配',   'role'),
    -- 数据一致性检查
    ('flow:consistency:check',   '触发一致性检查', 'consistency'),
    -- 附件管理
    ('flow:attachment:manage',   '管理流程附件',   'attachment'),
    -- 消息中心
    ('flow:notification:manage', '管理我的通知',   'notification')
ON DUPLICATE KEY UPDATE perm_name = VALUES(perm_name);

-- =============================================
-- 角色权限关联（管理员拥有全部权限）
-- =============================================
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
    ('flow_designer', 'flow:role:list'),
    ('flow_designer', 'flow:consistency:check'),
    ('flow_designer', 'flow:attachment:manage'),
    ('flow_designer', 'flow:notification:manage')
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
