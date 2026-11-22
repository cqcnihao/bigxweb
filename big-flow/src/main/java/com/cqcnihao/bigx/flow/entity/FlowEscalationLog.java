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
 * 自动升级日志实体
 * 
 * @author bigweb
 */
@Data
@EqualsAndHashCode(callSuper = false)
@Accessors(chain = true)
@TableName("flow_escalation_log")
@Schema(description = "自动升级日志")
public class FlowEscalationLog implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 主键ID
     */
    @TableId(value = "id", type= IdType.AUTO)
    @Schema(description = "主键ID")
    private Long id;

    /**
     * 升级规则ID
     */
    @Schema(description = "升级规则ID")
    private Long escalationId;

    /**
     * 任务ID
     */
    @Schema(description = "任务ID")
    private String taskId;

    /**
     * 流程实例ID
     */
    @Schema(description = "流程实例ID")
    private Long flowInstanceId;

    /**
     * 原办理人ID
     */
    @Schema(description = "原办理人ID")
    private String originalAssignee;

    /**
     * 升级目标用户ID
     */
    @Schema(description = "升级目标用户ID")
    private String targetUserId;

    /**
     * 升级级别
     */
    @Schema(description = "升级级别", example = "1")
    private Integer escalationLevel;

    /**
     * 触发原因
     */
    @Schema(description = "触发原因", example = "超时60分钟未审批")
    private String triggerReason;

    /**
     * 状态（success/failed）
     */
    @Schema(description = "状态", example = "success")
    private String status;

    /**
     * 错误信息
     */
    @Schema(description = "错误信息")
    private String errorMessage;

    /**
     * 通知发送状态
     */
    @Schema(description = "通知发送状态", example = "sent")
    private String notificationStatus;

    /**
     * 触发时间
     */
    @TableField(fill = FieldFill.INSERT)
    @Schema(description = "触发时间")
    private LocalDateTime triggerTime;

    /**
     * 备注
     */
    @Schema(description = "备注")
    private String remark;
}