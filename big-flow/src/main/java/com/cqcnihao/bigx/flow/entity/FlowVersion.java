package com.cqcnihao.bigx.flow.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 流程版本记录实体
 * 用于流程版本管理功能
 * 
 * @author bigweb
 */
@Data
@Accessors(chain = true)
@TableName("flow_version")
public class FlowVersion implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键ID */
    @TableId(type= IdType.AUTO)
    private Long id;

    /** 流程定义ID */
    private Long flowDefinitionId;

    /** 版本号 */
    private Integer versionNo;

    /** 版本描述 */
    private String description;

    /** Flowable流程定义ID */
    private String processDefinitionId;

    /** BPMN文件路径 */
    private String bpmnFilePath;

    /** 表单定义ID */
    private Long formDefinitionId;

    /** 是否当前激活版本 */
    private Boolean active;

    /** 发布人ID */
    private Long publishBy;

    /** 发布人姓名 */
    private String publishByName;

    /** 发布时间 */
    private LocalDateTime publishTime;

    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}