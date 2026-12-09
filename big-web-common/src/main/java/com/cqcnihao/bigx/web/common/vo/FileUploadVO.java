package com.cqcnihao.bigx.web.common.vo;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/** 分片上传进度/结果。 */
@Data
public class FileUploadVO {

    private String uploadId;

    private String fileName;

    private Long fileSize;

    private Integer chunkSize;

    private Integer totalChunks;

    /** 已上传分片索引（0-based），断点续传时客户端据此跳过 */
    private List<Integer> uploadedChunks;

    /** true = 秒传命中（文件已存在，无需再传分片）或合并完成 */
    private Boolean completed;

    /** 文件访问 URL（completed=true 时有值） */
    private String accessUrl;

    /** 0-上传中 2-完成 */
    private Integer status;

    private LocalDateTime createTime;
}
