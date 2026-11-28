package com.cqcnihao.bigx.auth.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * 菜单树节点 VO（对齐前端 MenuList.vue 表格字段：title/permission/visible/children）
 */
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
public class MenuVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    private Long parentId;

    /** 菜单名称（实体列 menu_name） */
    private String title;

    /** 菜单编码（实体列 menu_code，唯一键） */
    private String menuCode;

    private String path;

    private String component;

    private String icon;

    /** 绑定权限码（实体列 perms） */
    private String permission;

    /** 1-目录 2-菜单页面（实体列 menu_type） */
    private Integer type;

    private Integer sort;

    /** 0-隐藏 1-显示 */
    private Integer visible;

    /** 0-禁用 1-启用 */
    private Integer status;

    private List<MenuVO> children = new ArrayList<>();
}