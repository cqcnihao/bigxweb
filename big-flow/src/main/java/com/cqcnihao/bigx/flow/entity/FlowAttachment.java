package com.cqcnihao.bigx.flow.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 流程附件实体
 *
 * @author bigweb
 */
@Data
@Accessors(chain = true)
@TableName("flow_attachment")
public class FlowAttachment implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type= IdType.AUTO)
    private Long id;

    /** 关联流程实例ID */
    private Long flowInstanceId;

    /** 关联任务ID（可选，审批时上传） */
    private Long flowTaskId;

    /** 文件名 */
    private String fileName;

    /** 文件类型（mime type） */
    private String fileType;

    /** 文件大小（字节） */
    private Long fileSize;

    /** 文件存储路径 */
    private String filePath;

    /** 上传者ID */
    private String uploaderId;

    /** 上传者名称 */
    private String uploaderName;

    /** 备注 */
    private String remark;

    /** 下载次数 */
    private Integer downloadCount;

    /** 逻辑删除标识 */
    @TableLogic
    private Integer deleted;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}