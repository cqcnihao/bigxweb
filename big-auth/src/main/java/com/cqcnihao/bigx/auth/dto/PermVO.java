package com.cqcnihao.bigx.auth.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * 权限树节点 VO（对齐前端 PermList.vue / RoleList.vue 分配权限树：
 * 字段名 name/code/type/children，非实体列名）
 */
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
public class PermVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    private Long parentId;

    /** 权限显示名（实体列 perm_name） */
    private String name;

    /** 权限码（实体列 perm_code；目录节点为 *） */
    private String code;

    /** 1-目录 2-菜单 3-按钮（实体列 resource_type） */
    private Integer type;

    private Integer sort;

    /** 强关联：引用此权限码的菜单节点列表（"id:名称"），空数组表示无菜单引用 */
    private List<String> menuRefs = new ArrayList<>();

    private List<PermVO> children = new ArrayList<>();
}
