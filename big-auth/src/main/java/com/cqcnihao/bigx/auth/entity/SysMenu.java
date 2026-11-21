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
 * 系统菜单表 — 对齐 sys_auth.sql 结构。
 * 前端字段映射：title ↔ menu_name、permission ↔ perms、type ↔ menu_type。
 * menu_code 唯一键由后端生成（前端表单不含该字段）。
 */
@Data
@TableName("sys_menu")
public class SysMenu implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long parentId;

    /** 菜单显示名（前端 title） */
    private String menuName;

    @TableField("menu_code")
    private String menuCode;

    private String path;

    private String component;

    private String icon;

    /** 1-目录 2-菜单 3-按钮 */
    private Integer menuType;

    private Integer sort;

    /** 0-隐藏 1-显示 */
    private Integer visible;

    /** 0-禁用 1-启用 */
    private Integer status;

    /** 按钮关联的权限编码 */
    @TableField("perms")
    private String perms;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}