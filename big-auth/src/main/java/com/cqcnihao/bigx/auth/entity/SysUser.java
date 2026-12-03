package com.cqcnihao.bigx.auth.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 系统用户表 — 严格对齐线上真实库结构（15 列，含 dept_id / tenant_id / pwd_expire_time）。
 */
@Data
@TableName("sys_user")
public class SysUser implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    private String username;

    @TableField(select = false)
    private String password;

    /** 密码盐（hex 16B）。NULL = 存量无盐数据，登录按原 BCrypt 校验；密码变更时生成 */
    private String salt;

    private String nickname;

    private String avatar;

    private String email;

    private String phone;

    /** 部门ID（预留） */
    private Long deptId;

    /** 租户ID（预留） */
    private String tenantId;

    /** 0-禁用 1-启用 */
    private Integer status;

    /** 密码过期时间（预留） */
    private LocalDateTime pwdExpireTime;

    private LocalDateTime lastLoginTime;

    private String lastLoginIp;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}