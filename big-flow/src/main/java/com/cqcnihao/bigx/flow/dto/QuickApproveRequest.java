package com.cqcnihao.bigx.flow.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 移动端快速审批请求
 * 
 * @author bigweb
 */
@Data
public class QuickApproveRequest {

    /** 任务ID */
    @NotBlank(message = "任务ID不能为空")
    private String taskId;

    /** 用户ID */
    @NotBlank(message = "用户ID不能为空")
    private String userId;

    /** 用户姓名 */
    private String userName;

    /** 审批意见 */
    private String comment;
}
