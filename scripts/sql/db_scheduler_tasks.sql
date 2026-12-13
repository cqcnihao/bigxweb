-- =========================================================================
-- db-scheduler 调度表（MySQL 8+）
-- 数据库: cqc_db
--
-- 关键：表名必须与 application.yml 中 db-scheduler.table-name 一致。
-- 这里用 db_scheduler_tasks，避免与 Quartz 业务表 scheduled_tasks 冲突。
-- Quartz 自身的 11 张 QRTZ_ 表由 Quartz 管理，与本表无关。
-- =========================================================================

CREATE TABLE IF NOT EXISTS `db_scheduler_tasks` (
    `task_name`          varchar(100) NOT NULL,
    `task_instance`      varchar(100) NOT NULL,
    `task_data`          blob,
    `execution_time`     datetime(6)  NOT NULL,
    `picked`             BOOLEAN      NOT NULL,
    `picked_by`          varchar(50)  DEFAULT NULL,
    `last_success`       datetime(6)  DEFAULT NULL,
    `last_failure`       datetime(6)  DEFAULT NULL,
    `consecutive_failures` INT        DEFAULT NULL,
    `last_heartbeat`     datetime(6)  DEFAULT NULL,
    `version`            BIGINT       NOT NULL,
    `priority`           SMALLINT     DEFAULT NULL,
    PRIMARY KEY (`task_name`, `task_instance`),
    INDEX `execution_time_idx` (`execution_time`),
    INDEX `last_heartbeat_idx` (`last_heartbeat`),
    INDEX `priority_execution_time_idx` (`priority` DESC, `execution_time` ASC)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='db-scheduler 调度任务表';
