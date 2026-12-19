-- =========================================================================
-- Flowable Jet 主建表脚本（服务端库，MySQL 8+）
-- 共 12 张 CREATE TABLE IF NOT EXISTS；自带 CREATE DATABASE / USE，只能在服务端库整份执行。
-- 客户端库请勿整份跑本脚本，只执行 flowable-jet-client-schema.sql。
-- Flowable 的 ACT_* / FLW_* 引擎表由引擎首次启动自建（flowable.database-schema-update=true），不要手工建。
-- =========================================================================
CREATE DATABASE IF NOT EXISTS flowable_jet DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
USE flowable_jet;

CREATE TABLE IF NOT EXISTS jet_process_model (
    id           BIGINT       NOT NULL AUTO_INCREMENT,
    model_key    VARCHAR(64)  NOT NULL COMMENT '模型编码',
    name         VARCHAR(128) NOT NULL,
    group_code   VARCHAR(64)  DEFAULT NULL COMMENT '分组编码',
    form_key     VARCHAR(64)  DEFAULT NULL COMMENT '绑定表单',
    form_json    TEXT         DEFAULT NULL COMMENT 'form-create 规则 JSON',
    bpmn_xml     MEDIUMTEXT   DEFAULT NULL,
    version      INT          NOT NULL DEFAULT 1,
    status       VARCHAR(16)  NOT NULL DEFAULT 'DRAFT',
    created_by   VARCHAR(64)  DEFAULT NULL,
    tenant_id    VARCHAR(64)  DEFAULT NULL COMMENT '租户ID',
    created_at   DATETIME     DEFAULT CURRENT_TIMESTAMP,
    updated_at   DATETIME     DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_model_key (model_key, version)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='流程模型';

CREATE TABLE IF NOT EXISTS jet_form (
    id         BIGINT      NOT NULL AUTO_INCREMENT,
    form_key   VARCHAR(64) NOT NULL,
    name       VARCHAR(128) NOT NULL,
    form_json  TEXT        NOT NULL COMMENT 'form-create 规则 JSON',
    version    INT         NOT NULL DEFAULT 1,
    tenant_id  VARCHAR(64) DEFAULT NULL COMMENT '租户ID',
    updated_at DATETIME    DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_form_key (form_key, version)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='表单定义';

CREATE TABLE IF NOT EXISTS jet_group (
    group_code  VARCHAR(64) NOT NULL,
    name        VARCHAR(128) NOT NULL,
    parent_code VARCHAR(64) DEFAULT NULL,
    sort        INT DEFAULT 0,
    tenant_id   VARCHAR(64) DEFAULT NULL COMMENT '租户ID',
    enabled     TINYINT NOT NULL DEFAULT 1,
    PRIMARY KEY (group_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='流程分组';

CREATE TABLE IF NOT EXISTS jet_business_binding (
    id             BIGINT      NOT NULL AUTO_INCREMENT,
    business_type  VARCHAR(64) NOT NULL COMMENT '业务类型',
    process_key    VARCHAR(64) NOT NULL COMMENT '流程定义 key',
    process_version VARCHAR(32) DEFAULT NULL COMMENT 'NULL=最新版本',
    enabled        TINYINT NOT NULL DEFAULT 1,
    tenant_id      VARCHAR(64) DEFAULT NULL COMMENT '租户ID',
    updated_at     DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_business_type (business_type)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='业务类型与流程版本绑定';

CREATE TABLE IF NOT EXISTS jet_model_def (
    id                BIGINT NOT NULL AUTO_INCREMENT,
    model_id          BIGINT NOT NULL,
    process_def_id    VARCHAR(64) NOT NULL,
    process_def_key   VARCHAR(64) NOT NULL,
    process_def_name  VARCHAR(128) DEFAULT NULL,
    process_def_version INT NOT NULL,
    create_time       DATETIME DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id), KEY idx_def_model (model_id), KEY idx_def_key (process_def_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='模型部署版本快照';

CREATE TABLE IF NOT EXISTS jet_group_user (
    id         BIGINT NOT NULL AUTO_INCREMENT,
    group_code VARCHAR(64) NOT NULL,
    user_id    VARCHAR(64) NOT NULL,
    PRIMARY KEY (id), UNIQUE KEY uk_group_user (group_code,user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='分组候选人';

CREATE TABLE IF NOT EXISTS jet_flow_message_log (
    id                 BIGINT NOT NULL AUTO_INCREMENT,
    msg_id             VARCHAR(64) NOT NULL,
    process_instance_id VARCHAR(64) DEFAULT NULL,
    biz_type           VARCHAR(64) DEFAULT NULL,
    biz_id             VARCHAR(64) DEFAULT NULL,
    process_status     INT DEFAULT NULL,
    event_data         TEXT NOT NULL,
    topic              VARCHAR(128) DEFAULT NULL,
    status             TINYINT NOT NULL DEFAULT 0 COMMENT '0待发送 1已发送 2失败 3死信',
    retry_count        INT NOT NULL DEFAULT 0,
    next_retry_time    DATETIME DEFAULT CURRENT_TIMESTAMP,
    fail_reason        VARCHAR(1024) DEFAULT NULL,
    create_time        DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time        DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id), UNIQUE KEY uk_msg_id (msg_id),
    KEY idx_msg_pending (status,next_retry_time), KEY idx_msg_piid (process_instance_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='审批事件本地消息表(Kafka/进程内)';

CREATE TABLE IF NOT EXISTS jet_flow_event_idempotent (
    msg_id              VARCHAR(64) NOT NULL,
    process_instance_id VARCHAR(64) DEFAULT NULL,
    biz_type            VARCHAR(64) DEFAULT NULL,
    biz_id              VARCHAR(64) DEFAULT NULL,
    PRIMARY KEY (msg_id), KEY idx_fei_piid (process_instance_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='审批事件幂等表(服务端 Kafka/Feign 通道)';

CREATE TABLE IF NOT EXISTS jet_process_business (
    id                 BIGINT NOT NULL AUTO_INCREMENT,
    biz_id             VARCHAR(64) NOT NULL,
    biz_type           VARCHAR(64) NOT NULL,
    business_key       VARCHAR(128) DEFAULT NULL,
    process_instance_id VARCHAR(64) NOT NULL,
    title              VARCHAR(256) DEFAULT NULL,
    apply_user_id      VARCHAR(64) DEFAULT NULL,
    form_data          TEXT DEFAULT NULL,
    business_status    INT NOT NULL DEFAULT 1,
    finished           TINYINT NOT NULL DEFAULT 0,
    tenant_id          VARCHAR(64) DEFAULT NULL COMMENT '租户ID',
    PRIMARY KEY (id), UNIQUE KEY uk_business_piid (process_instance_id),
    KEY idx_business_biz (biz_id,biz_type), KEY idx_business_apply (apply_user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='业务流程单';

CREATE TABLE IF NOT EXISTS jet_task_relation (
    id                 BIGINT NOT NULL AUTO_INCREMENT,
    process_instance_id VARCHAR(64) NOT NULL,
    task_id            VARCHAR(64) DEFAULT NULL,
    user_id            VARCHAR(64) NOT NULL,
    taker_type         VARCHAR(32) DEFAULT NULL,
    opt_time           DATETIME DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id), KEY idx_tasker_piid (process_instance_id), KEY idx_tasker_user (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='流程关系人留痕';

CREATE TABLE IF NOT EXISTS jet_flow_cc (
    id                 BIGINT NOT NULL AUTO_INCREMENT,
    process_instance_id VARCHAR(64) NOT NULL,
    from_user_id       VARCHAR(64) DEFAULT NULL,
    to_user_id         VARCHAR(64) NOT NULL,
    read_flag          TINYINT NOT NULL DEFAULT 0,
    cc_time            DATETIME DEFAULT CURRENT_TIMESTAMP,
    tenant_id          VARCHAR(64) DEFAULT NULL COMMENT '租户ID',
    PRIMARY KEY (id), UNIQUE KEY uk_cc_instance_user (process_instance_id,to_user_id),
    KEY idx_cc_to_user (to_user_id,read_flag), KEY idx_cc_instance (process_instance_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='流程抄送';

CREATE TABLE IF NOT EXISTS jet_event_outbox (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    event_id      VARCHAR(64)  NOT NULL COMMENT '全局唯一，消费端幂等键',
    event_type    VARCHAR(64)  NOT NULL,
    payload       TEXT         NOT NULL,
    target_url    VARCHAR(512) DEFAULT NULL,
    status        VARCHAR(16)  NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/CLAIMING/FAILED/DEAD/SENT',
    attempts      INT          NOT NULL DEFAULT 0,
    next_retry_at DATETIME     DEFAULT CURRENT_TIMESTAMP,
    last_error    VARCHAR(1024) DEFAULT NULL,
    created_at    DATETIME     DEFAULT CURRENT_TIMESTAMP,
    updated_at    DATETIME     DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_event_id (event_id),
    KEY idx_retry (status, next_retry_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='审批事件本地消息表';

-- 共 12 张表：process_model / form / group / business_binding / model_def / group_user
--            flow_message_log / flow_event_idempotent / process_business / task_relation / flow_cc / event_outbox
