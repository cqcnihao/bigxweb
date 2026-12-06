package com.cqcnihao.bigx.auth.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 岗位表：行政岗位维度（总经理/技术经理/开发工程师…），与角色（权限集合）、部门（组织树）正交。
 * 关联走 sys_user_post（post_code 对齐 sys_user_role 的 code 关联惯例）。
 */
@Data
@TableName("sys_post")
public class SysPost implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 岗位编码，唯一，如 ceo / dev */
    private String postCode;

    private String postName;

    private Integer sort;

    /** 0-禁用 1-启用 */
    private Integer status;

    private String remark;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
