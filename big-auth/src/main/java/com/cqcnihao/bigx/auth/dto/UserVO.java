package com.cqcnihao.bigx.auth.dto;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 用户管理响应 VO（对齐前端表格字段：row.userId / roleIds 等；绝不回传密码）
 */
@Data
public class UserVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long userId;

    private String username;

    private String nickname;

    private String email;

    private String phone;

    private Long deptId;

    private String deptName;

    private String tenantId;

    /** 0-禁用 1-启用 */
    private Integer status;

    private LocalDateTime createTime;

    private LocalDateTime lastLoginTime;

    private String lastLoginIp;

    /** 已分配角色 ID 列表（sys_user_role.role_code → sys_role.id 映射回前端） */
    private List<Long> roleIds;

    /** 已分配岗位 ID 列表（sys_user_post.post_code → sys_post.id 映射回前端） */
    private List<Long> postIds;
}