-- =========================================================================
-- db-scheduler-ui 历史日志表（MySQL 8+）
-- 数据库: cqc_db
--
-- 来源：bekk/db-scheduler-ui 官方 sql/log-table/mysql.sql
-- 关键：表名必须与 application.yml 的 db-scheduler-log.table-name 一致。
-- 这里用 db_scheduler_execution_logs，与 Quartz 业务表 scheduled_execution_logs 隔离
-- （两者字段结构完全不同：本表用 time_started/time_finished/succeeded，
--   Quartz 表用 start_time/end_time/status，无法共用）。
--
-- 注意：id 由 db-scheduler-log 自行生成，非 AUTO_INCREMENT。
-- 索引内联在 CREATE TABLE 中，脚本可重复执行。
-- =========================================================================

CREATE TABLE IF NOT EXISTS `db_scheduler_execution_logs` (
    `id`                   BIGINT       NOT NULL,
    `task_name`            VARCHAR(250) NOT NULL,
    `task_instance`        VARCHAR(250) NOT NULL,
    `task_data`            BLOB,
    `picked_by`            VARCHAR(50),
    `time_started`         DATETIME(6)  NOT NULL,
    `time_finished`        DATETIME(6)  NOT NULL,
    `succeeded`            BOOLEAN      NOT NULL,
    `duration_ms`          BIGINT       NOT NULL,
    `exception_class`      VARCHAR(255),
    `exception_message`    TEXT,
    `exception_stacktrace` MEDIUMTEXT,
    PRIMARY KEY (`id`),
    KEY `stl_started_idx`         (`time_started`),
    KEY `stl_task_name_idx`       (`task_name`),
    KEY `stl_task_instance_idx`   (`task_name`, `task_instance`, `id`),
    KEY `stl_exception_class_idx` (`exception_class`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='db-scheduler 执行历史日志表';
