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
 * 系统权限表 — 严格对齐线上真实库结构。
 * 真实库列名: perm_code / perm_name（不是 permission_code / permission_name）。
 * 真实库无 description、update_time。
 */
@Data
@TableName("sys_permission")
public class SysPermission implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 权限编码 — 对应数据库列 perm_code */
    @TableField("perm_code")
    private String permCode;

    /** 权限显示名 — 对应数据库列 perm_name */
    @TableField("perm_name")
    private String permName;

    /** 1-API权限 2-菜单权限 3-按钮权限 */
    private Integer resourceType;

    /** 所属模块: auth/flow/vault/quartz */
    private String module;

    /** 父权限ID（树形预留） */
    private Long parentId;

    private Integer sort;

    /** 0-禁用 1-启用 */
    private Integer status;

    private LocalDateTime createTime;
}