package com.cqcnihao.bigx.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 权限管理请求体（对齐前端 PermList.vue formData；name/code/type 映射到
 * 实体 perm_name/perm_code/resource_type 列）
 */
@Data
public class PermDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 编辑时必填 */
    private Long id;

    /** 父权限 ID（0 为顶级） */
    @NotNull(message = "parentId 不能为空")
    private Long parentId;

    @NotBlank(message = "名称不能为空")
    @Size(max = 64, message = "名称长度不能超过 64 位")
    private String name;

    /** 权限码（目录节点用 * 占位） */
    @NotBlank(message = "权限码不能为空")
    @Size(max = 128, message = "权限码长度不能超过 128 位")
    private String code;

    /** 1-目录 2-菜单 3-按钮（实体列 resource_type） */
    @NotNull(message = "类型不能为空")
    private Integer type;

    private Integer sort;
}
