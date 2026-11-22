package com.cqcnihao.bigx.flow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.Map;

/**
 * 启动流程实例请求
 * 
 * @author bigweb
 */
@Data
@Schema(description = "启动流程实例请求")
public class StartProcessRequest {

    @Schema(description = "流程定义ID", example = "1", requiredMode = Schema.RequiredMode.REQUIRED)
    /** 流程定义ID */
    @NotNull(message = "流程定义ID不能为空")
    private Long flowDefinitionId;

    @Schema(description = "业务主键", example = "ORDER-2026-001")
    /** 业务主键 */
    private String businessKey;

    @Schema(description = "流程标题", example = "张三的请假申请", requiredMode = Schema.RequiredMode.REQUIRED)
    /** 流程标题 */
    @NotBlank(message = "流程标题不能为空")
    private String title;

    @Schema(description = "流程变量", example = "{\"days\": 3, \"reason\": \"个人事务\"}")
    /** 流程变量 */
    private Map<String, Object> variables;

    @Schema(description = "发起人ID", example = "1001")
    /** 发起人ID */
    private Long startUserId;

    @Schema(description = "发起人姓名", example = "张三")
    /** 发起人姓名 */
    private String startUserName;
}
