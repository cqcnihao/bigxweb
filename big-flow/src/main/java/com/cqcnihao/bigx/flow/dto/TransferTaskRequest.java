package com.cqcnihao.bigx.flow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 转办任务请求
 * 
 * @author bigweb
 */
@Data
@Schema(description = "转办任务请求")
public class TransferTaskRequest {

    @Schema(description = "任务ID", example = "12345", requiredMode = Schema.RequiredMode.REQUIRED)
    /** 任务ID */
    @NotBlank(message = "任务ID不能为空")
    private String taskId;

    @Schema(description = "目标办理人", example = "1002", requiredMode = Schema.RequiredMode.REQUIRED)
    /** 目标办理人 */
    @NotBlank(message = "目标办理人不能为空")
    private String targetAssignee;

    @Schema(description = "目标办理人姓名", example = "李四")
    /** 目标办理人姓名 */
    private String targetAssigneeName;

    @Schema(description = "转办原因", example = "工作繁忙，无法及时处理")
    /** 转办原因 */
    private String reason;
}
