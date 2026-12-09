package com.cqcnihao.bigx.web.common.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 分片上传记录：每片一条，唯一键 (upload_id, chunk_index) 保证幂等重传。 */
@Data
@TableName("file_upload_chunk")
public class FileUploadChunk {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String uploadId;

    /** 分片序号，从 0 开始 */
    private Integer chunkIndex;

    private Long chunkSize;

    private String chunkMd5;

    /** 分片临时文件路径（uploads/.chunks/{uploadId}/{index}.part） */
    private String chunkPath;

    private LocalDateTime createTime;

    @TableLogic
    private Integer deleted;
}
