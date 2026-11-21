package com.cqcnihao.bigx.auth.dto;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 角色管理响应 VO（对齐前端表格字段：roleId / roleName / remark / permIds 回显）
 */
@Data
public class RoleVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long roleId;

    private String roleName;

    private String roleCode;

    private Integer sort;

    private String remark;

    /** 0-禁用 1-启用 */
    private Integer status;

    private LocalDateTime createTime;

    /** 已分配权限 ID 列表（sys_role_permission.perm_code → sys_permission.id 反向映射） */
    private List<Long> permIds;
}
