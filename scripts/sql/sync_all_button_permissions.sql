-- 补齐所有菜单页面缺失的按钮权限项（menu_type=3）
-- 参考定时任务(menu_id=57)下的按钮结构，按各页面 hasPermission 权限码生成
-- 幂等：INSERT IGNORE + menu_code 唯一键

INSERT IGNORE INTO sys_menu (parent_id,menu_name,menu_code,path,component,icon,menu_type,sort,visible,status,perms) VALUES
-- 系统管理（3 个页面）
(67,'部门新增','auth-dept-create',NULL,NULL,NULL,3,1,1,1,'auth:dept:create'),
(67,'部门修改','auth-dept-update',NULL,NULL,NULL,3,2,1,1,'auth:dept:update'),
(67,'部门删除','auth-dept-delete',NULL,NULL,NULL,3,3,1,1,'auth:dept:delete'),
(69,'字典新增','auth-dict-create',NULL,NULL,NULL,3,1,1,1,'auth:dict:create'),
(69,'字典修改','auth-dict-update',NULL,NULL,NULL,3,2,1,1,'auth:dict:update'),
(69,'字典删除','auth-dict-delete',NULL,NULL,NULL,3,3,1,1,'auth:dict:delete'),
(69,'刷新缓存','auth-dict-refresh',NULL,NULL,NULL,3,4,1,1,'auth:dict:refresh'),
-- 流程引擎（21 个页面）
(73,'流程定义新增','flow-definition-create',NULL,NULL,NULL,3,1,1,1,'flow:definition:create'),
(73,'流程定义修改','flow-definition-update',NULL,NULL,NULL,3,2,1,1,'flow:definition:update'),
(73,'流程定义删除','flow-definition-delete',NULL,NULL,NULL,3,3,1,1,'flow:definition:delete'),
(73,'发布流程','flow-definition-publish',NULL,NULL,NULL,3,4,1,1,'flow:definition:publish'),
(73,'挂起流程','flow-definition-suspend',NULL,NULL,NULL,3,5,1,1,'flow:definition:suspend'),
(73,'恢复流程','flow-definition-resume',NULL,NULL,NULL,3,6,1,1,'flow:definition:resume'),
(74,'发起流程','flow-instance-start',NULL,NULL,NULL,3,1,1,1,'flow:instance:start'),
(74,'流程图','flow-instance-diagram',NULL,NULL,NULL,3,2,1,1,'flow:instance:diagram'),
(74,'审批历史','flow-instance-approvals',NULL,NULL,NULL,3,3,1,1,'flow:instance:approvals'),
(74,'挂起实例','flow-instance-suspend',NULL,NULL,NULL,3,4,1,1,'flow:instance:suspend'),
(74,'恢复实例','flow-instance-resume',NULL,NULL,NULL,3,5,1,1,'flow:instance:resume'),
(74,'终止实例','flow-instance-terminate',NULL,NULL,NULL,3,6,1,1,'flow:instance:terminate'),
(74,'催办','flow-instance-urge',NULL,NULL,NULL,3,7,1,1,'flow:instance:urge'),
(74,'撤回','flow-instance-withdraw',NULL,NULL,NULL,3,8,1,1,'flow:instance:withdraw'),
(74,'变量查看','flow-variable-list',NULL,NULL,NULL,3,9,1,1,'flow:variable:list'),
(74,'变量设置','flow-variable-set',NULL,NULL,NULL,3,10,1,1,'flow:variable:set'),
(74,'变量删除','flow-variable-delete',NULL,NULL,NULL,3,11,1,1,'flow:variable:delete'),
(75,'拾取任务','flow-task-claim',NULL,NULL,NULL,3,1,1,1,'flow:task:claim'),
(75,'归还任务','flow-task-unclaim',NULL,NULL,NULL,3,2,1,1,'flow:task:unclaim'),
(75,'完成任务','flow-task-complete',NULL,NULL,NULL,3,3,1,1,'flow:task:complete'),
(75,'驳回任务','flow-task-reject',NULL,NULL,NULL,3,4,1,1,'flow:task:reject'),
(75,'转办任务','flow-task-transfer',NULL,NULL,NULL,3,5,1,1,'flow:task:transfer'),
(75,'委派任务','flow-task-delegate',NULL,NULL,NULL,3,6,1,1,'flow:task:delegate'),
(75,'加签','flow-task-addsign',NULL,NULL,NULL,3,7,1,1,'flow:task:addSign'),
(75,'抄送','flow-task-cc',NULL,NULL,NULL,3,8,1,1,'flow:task:cc'),
(76,'分类新增','flow-category-create',NULL,NULL,NULL,3,1,1,1,'flow:category:create'),
(76,'分类修改','flow-category-update',NULL,NULL,NULL,3,2,1,1,'flow:category:update'),
(76,'分类删除','flow-category-delete',NULL,NULL,NULL,3,3,1,1,'flow:category:delete'),
(77,'模板新增','flow-template-create',NULL,NULL,NULL,3,1,1,1,'flow:template:create'),
(77,'模板修改','flow-template-update',NULL,NULL,NULL,3,2,1,1,'flow:template:update'),
(77,'模板删除','flow-template-delete',NULL,NULL,NULL,3,3,1,1,'flow:template:delete'),
(78,'表单新增','flow-form-create',NULL,NULL,NULL,3,1,1,1,'flow:form:create'),
(78,'表单修改','flow-form-update',NULL,NULL,NULL,3,2,1,1,'flow:form:update'),
(78,'表单发布','flow-form-publish',NULL,NULL,NULL,3,3,1,1,'flow:form:publish'),
(78,'表单删除','flow-form-delete',NULL,NULL,NULL,3,4,1,1,'flow:form:delete'),
(79,'候选组新增','flow-group-create',NULL,NULL,NULL,3,1,1,1,'flow:candidate-group:create'),
(79,'候选组修改','flow-group-update',NULL,NULL,NULL,3,2,1,1,'flow:candidate-group:update'),
(79,'候选组删除','flow-group-delete',NULL,NULL,NULL,3,3,1,1,'flow:candidate-group:delete'),
(79,'成员管理','flow-group-members',NULL,NULL,NULL,3,4,1,1,'flow:candidate-group:manage-members'),
(80,'清理日志','flow-log-clean',NULL,NULL,NULL,3,1,1,1,'flow:log:clean'),
(82,'版本回滚','flow-version-rollback',NULL,NULL,NULL,3,1,1,1,'flow:version:rollback'),
(83,'通知管理','flow-notification-manage',NULL,NULL,NULL,3,1,1,1,'flow:notification:manage'),
(84,'Webhook新增','flow-webhook-create',NULL,NULL,NULL,3,1,1,1,'flow:webhook:create'),
(84,'Webhook修改','flow-webhook-update',NULL,NULL,NULL,3,2,1,1,'flow:webhook:update'),
(84,'Webhook删除','flow-webhook-delete',NULL,NULL,NULL,3,3,1,1,'flow:webhook:delete'),
(84,'Webhook测试','flow-webhook-test',NULL,NULL,NULL,3,4,1,1,'flow:webhook:test'),
(85,'SLA新增','flow-sla-create',NULL,NULL,NULL,3,1,1,1,'flow:sla:create'),
(85,'SLA修改','flow-sla-update',NULL,NULL,NULL,3,2,1,1,'flow:sla:update'),
(85,'SLA删除','flow-sla-delete',NULL,NULL,NULL,3,3,1,1,'flow:sla:delete'),
(85,'SLA检查','flow-sla-check',NULL,NULL,NULL,3,4,1,1,'flow:sla:check'),
(86,'升级规则新增','flow-escalation-create',NULL,NULL,NULL,3,1,1,1,'flow:escalation:create'),
(86,'升级规则修改','flow-escalation-update',NULL,NULL,NULL,3,2,1,1,'flow:escalation:update'),
(86,'升级规则删除','flow-escalation-delete',NULL,NULL,NULL,3,3,1,1,'flow:escalation:delete'),
(86,'执行升级','flow-escalation-execute',NULL,NULL,NULL,3,4,1,1,'flow:escalation:execute'),
(87,'迁移管理','flow-migration-manage',NULL,NULL,NULL,3,1,1,1,'flow:migration:manage'),
(87,'恢复归档','flow-migration-restore',NULL,NULL,NULL,3,2,1,1,'flow:migration:restore'),
(88,'角色分配','flow-role-assign',NULL,NULL,NULL,3,1,1,1,'flow:role:assign'),
(90,'一致性巡检','flow-consistency-check',NULL,NULL,NULL,3,1,1,1,'flow:consistency:check'),
(91,'导出日志','flow-log-export',NULL,NULL,NULL,3,1,1,1,'flow:log:export'),
(92,'建模保存','flow-modeler-save',NULL,NULL,NULL,3,1,1,1,'flow:definition:create'),
(4,'一致性巡检','perm-consistency',NULL,NULL,NULL,3,5,1,1,'auth:perm:consistency');

-- 巡检权限码（强关联校验/巡检报表入口）
INSERT IGNORE INTO sys_permission (perm_code,perm_name,resource_type,module,parent_id,sort,status) VALUES
('auth:perm:consistency','权限一致性巡检',1,'auth',0,90,1);
INSERT IGNORE INTO sys_role_permission (role_code,perm_code) VALUES ('admin','auth:perm:consistency');

-- 巡检修复 1：日志批量删除拆分独立权限码（与任务删除区分资源）；同时补执行日志独立 list 权限（不再复用 job:list）
INSERT IGNORE INTO sys_permission (perm_code,perm_name,resource_type,module,parent_id,sort,status) VALUES
('quartz:log:list','执行日志查看',1,'quartz',0,15,1);
INSERT IGNORE INTO sys_role_permission (role_code,perm_code) VALUES ('admin','quartz:log:list');
INSERT IGNORE INTO sys_permission (perm_code,perm_name,resource_type,module,parent_id,sort,status) VALUES
('quartz:log:delete','执行日志批量删除',1,'quartz',0,20,1);
INSERT IGNORE INTO sys_role_permission (role_code,perm_code) VALUES ('admin','quartz:log:delete');
UPDATE sys_menu SET perms='quartz:log:delete',menu_name='删除日志' WHERE id=155 AND perms='quartz:job:delete';

-- 巡检修复 2：孤儿权限码菜单化（后端接口在用但无菜单入口的码）
INSERT IGNORE INTO sys_menu (parent_id,menu_name,menu_code,path,component,icon,menu_type,sort,visible,status,perms) VALUES
(74,'我的流程','btn-flow-instance-my',NULL,NULL,NULL,3,12,1,1,'flow:instance:my'),
(74,'附件管理','btn-flow-attachment',NULL,NULL,NULL,3,13,1,1,'flow:attachment:manage'),
(75,'任务列表','btn-flow-task-list',NULL,NULL,NULL,3,9,1,1,'flow:task:list'),
(75,'可拾取任务','btn-flow-task-claimable',NULL,NULL,NULL,3,10,1,1,'flow:task:claimable'),
(75,'已办任务','btn-flow-task-completed',NULL,NULL,NULL,3,11,1,1,'flow:task:completed'),
(80,'日志统计','btn-flow-log-stats',NULL,NULL,NULL,3,2,1,1,'flow:log:stats'),
(81,'超时任务','btn-flow-stat-timeout',NULL,NULL,NULL,3,1,1,1,'flow:statistics:timeout'),
(82,'发布版本','btn-flow-version-publish',NULL,NULL,NULL,3,2,1,1,'flow:version:publish'),
(84,'查看Webhook详情','btn-flow-webhook-view',NULL,NULL,NULL,3,5,1,1,'flow:webhook:view'),
(84,'手动触发Webhook','btn-flow-webhook-trigger',NULL,NULL,NULL,3,6,1,1,'flow:webhook:trigger'),
(86,'查看升级详情','btn-flow-escalation-view',NULL,NULL,NULL,3,5,1,1,'flow:escalation:view'),
(87,'归档统计','btn-flow-migration-stats',NULL,NULL,NULL,3,3,1,1,'flow:migration:stats'),
(88,'流程权限管理','btn-flow-permission-manage',NULL,NULL,NULL,3,2,1,1,'flow:permission:manage'),
(2,'踢人下线','user-kickout',NULL,NULL,NULL,3,6,1,1,'auth:kickout'),
(1,'在线管理','online','/auth/online','auth/OnlineList','Monitor',2,7,1,1,'auth:online:list'),
(361,'踢下线','online-kickout',NULL,NULL,NULL,3,1,1,1,'auth:kickout');

-- 在线管理权限码
INSERT IGNORE INTO sys_permission (perm_code,perm_name,resource_type,module,parent_id,sort,status) VALUES
('auth:online:list','在线用户查询',1,'auth',0,95,1);
INSERT IGNORE INTO sys_role_permission (role_code,perm_code) VALUES
('admin','auth:online:list'),('manager','auth:online:list');
INSERT IGNORE INTO sys_role_menu (role_code,menu_id) SELECT 'admin',id FROM sys_menu WHERE menu_code LIKE 'btn-flow-%';
INSERT IGNORE INTO sys_role_menu (role_code,menu_id) SELECT 'flow_admin',id FROM sys_menu WHERE menu_code LIKE 'btn-flow-%';

-- 巡检修复 3：角色双轨补齐（从已分配菜单派生缺失的权限码，幂等）
INSERT IGNORE INTO sys_role_permission (role_code,perm_code)
SELECT DISTINCT rm.role_code, m.perms
FROM sys_role_menu rm JOIN sys_menu m ON rm.menu_id=m.id
WHERE m.perms IS NOT NULL AND m.perms<>'';

-- admin 拥有全部按钮权限项
INSERT IGNORE INTO sys_role_menu (role_code,menu_id)
SELECT 'admin', id FROM sys_menu WHERE menu_type=3;
-- flow_admin 拥有流程引擎按钮权限
INSERT IGNORE INTO sys_role_menu (role_code,menu_id)
SELECT 'flow_admin', id FROM sys_menu WHERE menu_type=3 AND menu_code LIKE 'flow-%';
-- manager 拥有系统管理按钮权限
INSERT IGNORE INTO sys_role_menu (role_code,menu_id)
SELECT 'manager', id FROM sys_menu WHERE menu_type=3 AND menu_code LIKE 'auth-%';