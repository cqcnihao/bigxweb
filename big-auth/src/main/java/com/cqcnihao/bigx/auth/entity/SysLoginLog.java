package com.cqcnihao.bigx.auth.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 登录审计日志表 — 对齐 sys_auth.sql 结构（sys_login_log）。
 * 由 AuthServiceImpl.login 统一埋点：成功/失败各记一条，失败原因取业务异常文案。
 */
@Data
@TableName("sys_login_log")
public class SysLoginLog implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 成功时为用户 ID，失败（账号不存在等）为空 */
    private Long userId;

    private String username;

    /** 1-成功 0-失败 2-退出登录 3-强制退出（预留） 4-其他异常（预留） */
    private Integer loginStatus;

    private String failReason;

    private String loginIp;

    /** IP 归属地（预留） */
    private String loginLocation;

    private String userAgent;

    private LocalDateTime loginTime;
}