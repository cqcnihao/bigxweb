-- =============================================================
-- 文件分片上传（断点续传）表结构
-- 宿主服务需开启 file.upload.server-enabled=true 才暴露 /file/** 端点
-- 幂等设计：CREATE TABLE IF NOT EXISTS，可重复执行
-- =============================================================

-- 上传任务主表：upload_id 由服务端生成 UUID；file_md5 用于秒传与续传判定
CREATE TABLE IF NOT EXISTS `file_upload_task` (
    `id`              BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    `upload_id`       VARCHAR(64)  NOT NULL COMMENT '上传批次号（服务端UUID）',
    `file_name`       VARCHAR(255) NOT NULL COMMENT '清洗后的文件名',
    `file_size`       BIGINT       NOT NULL COMMENT '文件总字节数',
    `chunk_size`      INT          NOT NULL COMMENT '每片字节数',
    `total_chunks`    INT          NOT NULL COMMENT '总分片数',
    `uploaded_chunks` INT          NOT NULL DEFAULT 0 COMMENT '已上传分片数',
    `file_md5`        VARCHAR(64)  NOT NULL COMMENT '整文件MD5（秒传/续传依据）',
    `storage_path`    VARCHAR(512) DEFAULT NULL COMMENT '合并后文件磁盘路径',
    `access_url`      VARCHAR(512) DEFAULT NULL COMMENT '静态访问URL',
    `status`          TINYINT      NOT NULL DEFAULT 0 COMMENT '0-上传中 1-合并中 2-完成 3-失败',
    `create_by`       BIGINT       DEFAULT NULL COMMENT '上传用户ID',
    `create_by_name`  VARCHAR(64)  DEFAULT NULL COMMENT '上传用户名',
    `create_time`     DATETIME     DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time`     DATETIME     DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `deleted`         TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-正常 1-已删除',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_upload_id` (`upload_id`),
    KEY `idx_md5_status` (`file_md5`, `status`, `deleted`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='文件上传任务（分片/断点续传）';

-- 分片记录表：唯一键保证重传幂等
CREATE TABLE IF NOT EXISTS `file_upload_chunk` (
    `id`          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    `upload_id`   VARCHAR(64)  NOT NULL COMMENT '上传批次号',
    `chunk_index` INT          NOT NULL COMMENT '分片序号（0-based）',
    `chunk_size`  BIGINT       NOT NULL COMMENT '分片字节数',
    `chunk_md5`   VARCHAR(64)  DEFAULT NULL COMMENT '分片MD5',
    `chunk_path`  VARCHAR(512) NOT NULL COMMENT '分片临时文件路径',
    `create_time` DATETIME     DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `deleted`     TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-正常 1-已删除',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_upload_chunk` (`upload_id`, `chunk_index`),
    KEY `idx_upload_id` (`upload_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='文件上传分片记录';
