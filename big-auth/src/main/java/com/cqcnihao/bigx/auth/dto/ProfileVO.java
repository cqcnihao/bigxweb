package com.cqcnihao.bigx.auth.dto;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 个人信息 VO：当前登录人完整资料（不回传密码/盐）。
 * 附加部门名称与最近登录信息，供个人中心页一次拉全。
 */
@Data
public class ProfileVO {

    private Long userId;
    private String username;
    private String nickname;
    private String email;
    private String phone;
    private Long deptId;
    private String deptName;
    /** 角色 code 列表（如 admin） */
    private List<String> roles;
    private LocalDateTime lastLoginTime;
    private String lastLoginIp;
    private LocalDateTime createTime;
}
