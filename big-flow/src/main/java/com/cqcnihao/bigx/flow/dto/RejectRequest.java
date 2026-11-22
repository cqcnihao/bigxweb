package com.cqcnihao.bigx.flow.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.util.Map;

/**
 * 驳回到指定节点请求
 * 
 * @author bigweb
 */
@Data
public class RejectRequest {

    /** 任务ID */
    @NotBlank(message = "任务ID不能为空")
    private String taskId;

    /** 驳回原因 */
    @NotBlank(message = "驳回原因不能为空")
    private String reason;

    /** 目标节点Key（为空则驳回到发起人） */
    private String targetNodeKey;

    /** 流程变量 */
    private Map<String, Object> variables;
}
