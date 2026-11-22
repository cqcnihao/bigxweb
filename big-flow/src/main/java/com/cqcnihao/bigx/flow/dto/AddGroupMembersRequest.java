package com.cqcnihao.bigx.flow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

/**
 * 添加组成员请求
 * 
 * @author bigweb
 */
@Data
@Schema(description = "添加组成员请求")
public class AddGroupMembersRequest {

    @Schema(description = "组ID", example = "1", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "组ID不能为空")
    private Long groupId;

    @Schema(description = "成员用户ID列表", example = "[\"1001\", \"1002\", \"1003\"]", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotEmpty(message = "成员列表不能为空")
    private List<String> userIds;

    @Schema(description = "成员姓名映射（可选，key为userId）", example = "{\"1001\": \"张三\", \"1002\": \"李四\"}")
    private java.util.Map<String, String> userNames;
}
