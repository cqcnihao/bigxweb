package com.cqcnihao.bigx.flow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

import java.util.List;
import java.util.Map;

/**
 * 批量完成任务请求（PC端通用版）
 * 
 * @author bigweb
 */
@Data
@Schema(description = "批量完成任务请求")
public class BatchCompleteTaskRequest {

    @Schema(description = "任务ID列表", example = "[\"12345\", \"12346\", \"12347\"]", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotEmpty(message = "任务ID列表不能为空")
    private List<String> taskIds;

    @Schema(description = "操作类型", example = "approve", allowableValues = {"approve", "reject", "transfer"}, requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "操作类型不能为空")
    private String action;

    @Schema(description = "统一审批意见", example = "批量同意")
    private String comment;

    @Schema(description = "每个任务的独立意见（可选，key为taskId）", example = "{\"12345\": \"同意\", \"12346\": \"同意\"}")
    private Map<String, String> taskComments;

    @Schema(description = "目标办理人（转办时使用）", example = "1002")
    private String targetAssignee;

    @Schema(description = "目标办理人姓名（转办时使用）", example = "李四")
    private String targetAssigneeName;

    @Schema(description = "流程变量", example = "{\"approved\": true}")
    private Map<String, Object> variables;
}
