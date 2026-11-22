package com.cqcnihao.bigx.flow.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/**
 * 移动端批量审批请求
 * 
 * @author bigweb
 */
@Data
public class BatchApproveRequest {

    /** 任务ID列表 */
    @NotEmpty(message = "任务ID列表不能为空")
    @Size(max = 50, message = "单次批量审批最多50个任务")
    private List<String> taskIds;

    /** 用户ID */
    @NotBlank(message = "用户ID不能为空")
    private String userId;

    /** 用户姓名 */
    private String userName;
}
