package com.cqcnihao.bigx.auth.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 用户-岗位关联：复合主键 (user_id, post_code)，
 * post_code 对齐 sys_user_role 的 code 关联惯例（前端提交 postIds，落库前做 id→code 映射）。
 */
@Data
@TableName("sys_user_post")
public class SysUserPost implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long userId;

    private String postCode;
}
