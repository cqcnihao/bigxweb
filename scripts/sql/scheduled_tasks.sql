-- =========================================================================
-- 定时任务调度模块建表脚本
-- 数据库: cqc_db / MySQL 8+ / utf8mb4_unicode_ci / InnoDB
--
-- 两张核心表:
--   scheduled_tasks         — 任务元数据（管理后台 CRUD 的数据源）
--   scheduled_execution_logs — 执行日志（每次触发落一条）
--
-- Quartz 自身的 QRTZ_* 表由 spring-boot-starter-quartz 自动创建，
-- 本脚本仅负责业务层的任务注册表 + 执行审计。
-- =========================================================================

CREATE TABLE IF NOT EXISTS `scheduled_tasks` (
    `id`              bigint       NOT NULL AUTO_INCREMENT,
    `job_name`        varchar(128) NOT NULL COMMENT '任务名称（Quartz JobKey.name）',
    `job_group`       varchar(64)  DEFAULT 'DEFAULT' COMMENT '任务分组（Quartz JobKey.group）',
    `invoke_target`   varchar(512) NOT NULL COMMENT '调用目标：类名#方法名(参数)，如 bizProductServiceImpl#syncDailyProduct()',
    `cron_expression` varchar(128) NOT NULL COMMENT 'Cron 表达式，如 0 0/5 * * * ?',
    `misfire_policy`  varchar(32)  DEFAULT '立即执行一次' COMMENT '错失执行策略: 立即执行一次/放弃执行/忽略并继续',
    `concurrent`      tinyint      DEFAULT '0' COMMENT '0-禁止并发（@DisallowConcurrentExecution） 1-允许并发',
    `status`          tinyint      DEFAULT '1' COMMENT '0-暂停 1-运行中',
    `remark`          varchar(512) DEFAULT NULL COMMENT '备注',
    `last_run_time`   datetime     DEFAULT NULL COMMENT '上次执行开始时间',
    `next_run_time`   datetime     DEFAULT NULL COMMENT '下次预计执行时间',
    `create_by`       bigint       DEFAULT NULL,
    `create_time`     datetime     DEFAULT CURRENT_TIMESTAMP,
    `update_time`     datetime     DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_job_name_group` (`job_name`, `job_group`),
    KEY `idx_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='定时任务注册表';

CREATE TABLE IF NOT EXISTS `scheduled_execution_logs` (
    `id`              bigint       NOT NULL AUTO_INCREMENT,
    `task_id`         bigint       NOT NULL COMMENT '关联 scheduled_tasks.id',
    `job_name`        varchar(128) NOT NULL COMMENT '冗余任务名（方便查询）',
    `job_group`       varchar(64)  DEFAULT 'DEFAULT',
    `invoke_target`   varchar(512) DEFAULT NULL,
    `cron_expression` varchar(128) DEFAULT NULL,
    `trigger_type`    varchar(16)  DEFAULT 'SCHEDULED' COMMENT 'SCHEDULED-定时 TRIGGERED-手动触发',
    `start_time`      datetime     NOT NULL COMMENT '执行开始时间',
    `end_time`        datetime     DEFAULT NULL COMMENT '执行结束时间',
    `duration_ms`     bigint       DEFAULT NULL COMMENT '耗时（毫秒）',
    `status`          tinyint      DEFAULT NULL COMMENT '1-成功 0-失败',
    `error_message`   text         DEFAULT NULL COMMENT '异常堆栈',
    `create_time`     datetime     DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    KEY `idx_task_id` (`task_id`),
    KEY `idx_start_time` (`start_time`),
    KEY `idx_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='定时任务执行日志';

-- =========================================================================
-- Quartz 调度表（spring-boot-starter-quartz 启动时自动创建，
-- 这里显式给出 DDL 以便全新建库时统一初始化；若应用已自动创建则跳过）
-- =========================================================================