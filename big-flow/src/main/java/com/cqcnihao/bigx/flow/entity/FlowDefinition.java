package com.cqcnihao.bigx.flow.entity;

import com.baomidou.mybatisplus.annotation.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 流程定义实体
 * 
 * @author bigweb
 */
@Data
@Accessors(chain = true)
@TableName("flow_definition")
public class FlowDefinition implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 主键ID
     */
    @TableId(type= IdType.AUTO)
    private Long id;

    /**
     * 流程编码（唯一）
     */
    @NotBlank(message = "流程编码不能为空")
    @Size(max = 100, message = "流程编码长度不能超过100个字符")
    private String flowCode;

    /**
     * 流程名称
     */
    @NotBlank(message = "流程名称不能为空")
    @Size(max = 200, message = "流程名称长度不能超过200个字符")
    private String flowName;

    /**
     * 流程分类
     */
    private String category;

    /**
     * 流程描述
     */
    private String description;

    /**
     * Flowable流程定义ID
     */
    private String processDefinitionId;

    /**
     * 流程定义Key
     */
    private String processDefinitionKey;

    /**
     * 流程版本（业务版本号，由 FlowVersionService 管理）
     * 注：并发保护由 DistributedLockService + @Transactional 承担，不使用乐观锁
     */
    private Integer version;

    /**
     * 状态：0-草稿，1-已发布，2-已停用
     */
    private Integer status;

    /**
     * BPMN文件路径
     */
    private String bpmnFilePath;

    /**
     * 流程图标路径
     */
    private String iconPath;

    /**
     * 创建人ID（业务层设置，非自动填充）
     */
    private Long createBy;

    /**
     * 创建人姓名（业务层设置，非自动填充）
     */
    private String createByName;

    /**
     * 创建时间
     */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /**
     * 更新人ID（业务层设置，非自动填充）
     */
    private Long updateBy;

    /**
     * 更新人姓名（业务层设置，非自动填充）
     */
    private String updateByName;

    /**
     * 更新时间
     */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /**
     * 逻辑删除标识
     */
    @TableLogic
    private Integer deleted;
}