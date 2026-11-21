package com.cqcnihao.bigx.auth.dto;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 登录日志 VO（对齐 sys_login_log 列；管理端分页查询用）
 */
@Data
public class LoginLogVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    private Long userId;

    private String username;

    /** 1-成功 0-失败 */
    private Integer loginStatus;

    private String failReason;

    private String loginIp;

    private String loginLocation;

    private String userAgent;

    private LocalDateTime loginTime;
}