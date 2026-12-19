-- =========================================================================
-- Flowable Jet 客户端库建表脚本（MySQL 8+）
-- 只在客户端库执行本文件；切勿在客户端库整份执行 sql/flowable-jet.sql（那是服务端脚本，自带 CREATE DATABASE/USE flowable_jet）。
-- jet_flow_event_idempotent 同时被两库使用：服务端主脚本已含；Kafka 客户端消费端也需本文件这份。
-- =========================================================================
CREATE TABLE IF NOT EXISTS jet_event_received (
    event_id   VARCHAR(64) NOT NULL COMMENT '与服务端 outbox event_id 一致',
    event_type VARCHAR(64) NOT NULL,
    received_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (event_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='审批事件消费幂等表';

-- Kafka/Feign 通道：core DefaultApprovalStatusNotify 按 msgId 幂等去重
CREATE TABLE IF NOT EXISTS jet_flow_event_idempotent (
    msg_id              VARCHAR(64) NOT NULL,
    process_instance_id VARCHAR(64) DEFAULT NULL,
    biz_type            VARCHAR(64) DEFAULT NULL,
    biz_id              VARCHAR(64) DEFAULT NULL,
    PRIMARY KEY (msg_id), KEY idx_fei_piid (process_instance_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='Kafka/Feign 审批事件幂等表';

CREATE TABLE IF NOT EXISTS jet_flow_dead_letter (
    id             BIGINT NOT NULL AUTO_INCREMENT,
    original_topic VARCHAR(128) NOT NULL,
    partition_id   INT NOT NULL,
    offset_val     BIGINT NOT NULL,
    message_key    VARCHAR(128) DEFAULT NULL,
    value          TEXT DEFAULT NULL,
    status         INT NOT NULL DEFAULT 0,
    retry_count    INT NOT NULL DEFAULT 0,
    create_time    DATETIME DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id), UNIQUE KEY uk_topic_partition_offset (original_topic,partition_id,offset_val)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='审批事件死信表';
