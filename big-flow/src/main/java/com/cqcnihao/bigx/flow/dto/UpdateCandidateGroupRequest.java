package com.cqcnihao.bigx.flow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 更新候选组请求
 * 
 * @author bigweb
 */
@Data
@Schema(description = "更新候选组请求")
public class UpdateCandidateGroupRequest {

    @Schema(description = "主键ID", example = "1", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "ID不能为空")
    private Long id;

    @Schema(description = "组名称", example = "部门经理组", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "组名称不能为空")
    private String groupName;

    @Schema(description = "组描述", example = "负责各部门审批的经理")
    private String description;

    @Schema(description = "备注")
    private String remark;
}
