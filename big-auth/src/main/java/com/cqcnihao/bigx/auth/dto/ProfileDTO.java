package com.cqcnihao.bigx.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 自助修改个人资料 DTO（当前登录人，仅限昵称/邮箱/手机号三项；
 * username/部门/角色/状态等管理字段不可通过本入口变更）
 */
@Data
public class ProfileDTO {

    @Size(max = 64, message = "昵称长度不能超过 64")
    private String nickname;

    @Size(max = 128, message = "邮箱长度不能超过 128")
    @Email(message = "邮箱格式不正确")
    private String email;

    @Size(max = 20, message = "手机号长度不能超过 20")
    @Pattern(regexp = "^\\+?[0-9][0-9 -]{3,18}$", message = "手机号格式不正确")
    private String phone;
}
