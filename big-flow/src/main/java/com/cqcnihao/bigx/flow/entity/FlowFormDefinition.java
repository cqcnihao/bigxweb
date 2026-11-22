package com.cqcnihao.bigx.flow.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 流程表单定义实体
 * 用于流程表单设计器功能
 * 
 * @author bigweb
 */
@Data
@Accessors(chain = true)
@TableName("flow_form_definition")
public class FlowFormDefinition implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键ID */
    @TableId(type= IdType.AUTO)
    private Long id;

    /** 表单编码（唯一） */
    private String formCode;

    /** 表单名称 */
    private String formName;

    /** 表单描述 */
    private String description;

    /** 表单JSON Schema（用于动态表单渲染） */
    @TableField(value = "form_schema")
    private String formSchema;

    /** 关联流程定义ID */
    private Long flowDefinitionId;

    /** 版本号 */
    @Version
    private Integer version;

    /** 状态：0-草稿，1-已发布，2-已停用 */
    private Integer status;

    /** 创建人ID */
    private Long createBy;

    /** 创建人姓名 */
    private String createByName;

    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /** 更新时间 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /** 逻辑删除标识 */
    @TableLogic
    private Integer deleted;
}