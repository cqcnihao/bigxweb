-- =========================================================================
-- 迁移：外来资源白名单增加"所需权限码"
-- 状态：✅ 已执行完毕（cqc_db / big_business / flowable），**勿重跑**
--
-- 适用：仅"老库升级"。新建库直接执行 sys_external_resource.sql（已含该列），不要执行本文件。
-- 说明：MySQL 8.0 的 ADD COLUMN 不支持 IF NOT EXISTS，重复执行会报 1060（列已存在），
--       可忽略该错误，或先确认列是否已存在再执行。
-- =========================================================================

ALTER TABLE sys_external_resource
    ADD COLUMN permission_code VARCHAR(64) DEFAULT NULL
    COMMENT '所需权限码；auth_mode=PERM 时必填' AFTER auth_mode;

-- db-scheduler-ui 升级为：登录 + quartz:log:list
UPDATE sys_external_resource
   SET auth_mode = 'PERM',
       permission_code = 'quartz:log:list',
       remark = '网关注入 Authorization；下游校验登录 + quartz:log:list'
 WHERE resource_code = 'db-scheduler-ui';
