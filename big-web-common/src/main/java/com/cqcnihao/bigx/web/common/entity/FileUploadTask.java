package com.cqcnihao.bigx.web.common.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 文件上传任务（分片/断点续传主记录）。
 * 秒传依据 file_md5 + status=2；续传依据 file_md5 + file_size + status=0 复用 upload_id。
 */
@Data
@TableName("file_upload_task")
public class FileUploadTask {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 服务端生成的批次号（UUID），不接受客户端传入，防路径穿越 */
    private String uploadId;

    private String fileName;

    private Long fileSize;

    private Integer chunkSize;

    private Integer totalChunks;

    private Integer uploadedChunks;

    /** 整文件 MD5（Base64 或 32 位 hex 均可，由调用方计算） */
    private String fileMd5;

    /** 合并后的最终文件磁盘路径 */
    private String storagePath;

    /** 静态访问 URL（/upload/yyyy/MM/dd/xxx） */
    private String accessUrl;

    /** 0-上传中 1-合并中 2-完成 3-失败 */
    private Integer status;

    private Long createBy;

    private String createByName;

    @TableField("create_time")
    private LocalDateTime createTime;

    @TableField("update_time")
    private LocalDateTime updateTime;

    @TableLogic
    private Integer deleted;
}
