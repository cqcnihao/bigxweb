package com.cqcnihao.bigx.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 角色管理请求体（对齐前端 RoleList.vue formData；remark 映射到实体 description 列）
 */
@Data
public class RoleDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 编辑时必填 */
    private Long roleId;

    @NotBlank(message = "角色名称不能为空")
    @Size(max = 64, message = "角色名称长度不能超过 64 位")
    private String roleName;

    @NotBlank(message = "角色编码不能为空")
    @Size(max = 64, message = "角色编码长度不能超过 64 位")
    private String roleCode;

    private Integer sort;

    /** 0-禁用 1-启用 */
    private Integer status;

    /** 数据权限：1-全部 2-本部门及以下 3-仅本部门 4-仅本人 */
    private Integer dataScope;

    /** 备注（实体列为 description） */
    @Size(max = 255, message = "备注长度不能超过 255 位")
    private String remark;
}
