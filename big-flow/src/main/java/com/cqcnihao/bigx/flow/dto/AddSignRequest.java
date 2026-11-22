package com.cqcnihao.bigx.flow.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

import java.util.List;

/**
 * 加签请求（动态增加审批人）
 * 
 * @author bigweb
 */
@Data
public class AddSignRequest {

    /** 当前任务ID */
    @NotBlank(message = "任务ID不能为空")
    private String taskId;

    /** 加签用户ID列表 */
    @NotEmpty(message = "加签用户不能为空")
    private List<String> userIds;

    /** 加签用户姓名列表（与userIds对应） */
    private List<String> userNames;

    /** 加签方式：before-前加签（先审批），after-后加签（后审批），parallel-并行加签 */
    @NotBlank(message = "加签方式不能为空")
    @Pattern(regexp = "before|after|parallel", message = "加签方式必须为 before、after 或 parallel")
    private String signType;

    /** 加签原因 */
    private String reason;
}
