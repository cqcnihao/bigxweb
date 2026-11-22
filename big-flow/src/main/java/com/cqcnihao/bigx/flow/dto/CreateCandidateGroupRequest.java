package com.cqcnihao.bigx.flow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 创建候选组请求
 * 
 * @author bigweb
 */
@Data
@Schema(description = "创建候选组请求")
public class CreateCandidateGroupRequest {

    @Schema(description = "组编码", example = "DEPT_MANAGER", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "组编码不能为空")
    private String groupCode;

    @Schema(description = "组名称", example = "部门经理组", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "组名称不能为空")
    private String groupName;

    @Schema(description = "组描述", example = "负责各部门审批的经理")
    private String description;

    @Schema(description = "备注")
    private String remark;
}
