package com.cqcnihao.bigx.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 菜单管理请求体（对齐前端 MenuList.vue formData；title/permission/type 映射
 * 实体 menu_name/perms/menu_type；menu_code 由后端生成）
 */
@Data
public class MenuDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 编辑时必填 */
    private Long id;

    /** 父菜单 ID（0 为顶级） */
    @NotNull(message = "parentId 不能为空")
    private Long parentId;

    @NotBlank(message = "菜单名称不能为空")
    @Size(max = 64, message = "菜单名称长度不能超过 64 位")
    private String title;

    /** 菜单编码：新增时可留空（后端自动生成），编辑时可修改但需唯一 */
    @Size(max = 64, message = "菜单编码长度不能超过 64 位")
    private String menuCode;

    @Size(max = 256, message = "路由路径长度不能超过 256 位")
    private String path;

    @Size(max = 256, message = "组件路径长度不能超过 256 位")
    private String component;

    @Size(max = 64, message = "图标长度不能超过 64 位")
    private String icon;

    /** 绑定权限码（实体列 perms） */
    @Size(max = 128, message = "权限码长度不能超过 128 位")
    private String permission;

    /** 1-目录 2-菜单页面（实体列 menu_type） */
    @NotNull(message = "类型不能为空")
    private Integer type;

    private Integer sort;

    /** 0-隐藏 1-显示 */
    private Integer visible;

    /** 0-禁用 1-启用 */
    private Integer status;
}