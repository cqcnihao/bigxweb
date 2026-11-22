package com.cqcnihao.bigx.flow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

import java.util.Map;

/**
 * 完成任务请求
 * 
 * @author bigweb
 */
@Data
@Schema(description = "完成任务请求")
public class CompleteTaskRequest {

    @Schema(description = "任务ID", example = "12345", requiredMode = Schema.RequiredMode.REQUIRED)
    /** 任务ID */
    @NotBlank(message = "任务ID不能为空")
    private String taskId;

    @Schema(description = "审批动作", example = "approve", allowableValues = {"approve", "reject"}, requiredMode = Schema.RequiredMode.REQUIRED)
    /** 审批动作：approve-同意，reject-拒绝 */
    @NotBlank(message = "审批动作不能为空")
    @Pattern(regexp = "approve|reject", message = "审批动作必须为 approve 或 reject")
    private String action;

    @Schema(description = "审批意见", example = "同意申请")
    /** 审批意见 */
    private String comment;

    @Schema(description = "附件路径", example = "/uploads/approval/2026/06/file.pdf")
    /** 附件路径 */
    private String attachment;

    @Schema(description = "流程变量", example = "{\"approved\": true, \"amount\": 1000}")
    /** 流程变量 */
    private Map<String, Object> variables;
}
