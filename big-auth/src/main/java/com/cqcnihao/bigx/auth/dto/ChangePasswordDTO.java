package com.cqcnihao.bigx.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 自助修改密码 DTO：需验证旧密码；新密码与旧密码相同则拒绝。
 * 密码字段经国密信封传输（AuthController 类级 @SmEncrypt），日志不落明文。
 */
@Data
public class ChangePasswordDTO {

    @NotBlank(message = "旧密码不能为空")
    private String oldPassword;

    @NotBlank(message = "新密码不能为空")
    @Size(min = 6, max = 64, message = "新密码长度必须为 6-64 位")
    private String newPassword;
}
