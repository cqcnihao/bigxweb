package com.cqcnihao.bigx.flow.entity;

import com.baomidou.mybatisplus.annotation.*;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 自动升级配置实体
 * 
 * @author bigweb
 */
@Data
@EqualsAndHashCode(callSuper = false)
@Accessors(chain = true)
@TableName("flow_escalation")
@Schema(description = "自动升级配置")
public class FlowEscalation implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 主键ID
     */
    @TableId(value = "id", type= IdType.AUTO)
    @Schema(description = "主键ID", example = "1")
    private Long id;

    /**
     * 规则名称
     */
    @Schema(description = "规则名称", example = "超时未审批自动升级")
    private String ruleName;

    /**
     * 流程定义Key（为空则应用于所有流程）
     */
    @Schema(description = "流程定义Key", example = "leave_approval")
    private String processDefinitionKey;

    /**
     * 触发条件类型（timeout/count）
     */
    @Schema(description = "触发条件类型", example = "timeout")
    private String triggerType;

    /**
     * 超时时间（分钟）
     */
    @Schema(description = "超时时间（分钟）", example = "60")
    private Integer timeoutMinutes;

    /**
     * 升级级别（1-主管，2-经理，3-总监）
     */
    @Schema(description = "升级级别", example = "1")
    private Integer escalationLevel;

    /**
     * 升级目标用户ID
     */
    @Schema(description = "升级目标用户ID", example = "1002")
    private String targetUserId;

    /**
     * 升级目标角色
     */
    @Schema(description = "升级目标角色", example = "manager")
    private String targetRole;

    /**
     * 通知方式（email/sms站内信）
     */
    @Schema(description = "通知方式", example = "email,in_app")
    private String notificationMethods;

    /**
     * 是否自动转办（1-是，0-否）
     */
    @Schema(description = "是否自动转办", example = "1")
    private Integer autoTransfer;

    /**
     * 状态（1-启用，0-禁用）
     */
    @Schema(description = "状态", example = "1")
    private Integer status;

    /**
     * 优先级（数字越小优先级越高）
     */
    @Schema(description = "优先级", example = "1")
    private Integer priority;

    /**
     * 描述
     */
    @Schema(description = "描述", example = "任务超过60分钟未审批，自动升级到主管")
    private String description;

    /**
     * 创建人ID
     */
    @TableField(fill = FieldFill.INSERT)
    @Schema(description = "创建人ID")
    private Long createBy;

    /**
     * 创建人姓名
     */
    @Schema(description = "创建人姓名")
    private String createByName;

    /**
     * 创建时间
     */
    @TableField(fill = FieldFill.INSERT)
    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    /**
     * 更新时间
     */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    @Schema(description = "更新时间")
    private LocalDateTime updateTime;

    /**
     * 备注
     */
    @Schema(description = "备注")
    private String remark;
}