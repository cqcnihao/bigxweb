package com.cqcnihao.bigx.auth.dto;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 岗位管理响应 VO（含关联用户数，供删除前提示与列表展示）
 */
@Data
public class PostVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long postId;

    private String postCode;

    private String postName;

    private Integer sort;

    private Integer status;

    private String remark;

    /** 关联用户数（sys_user_post 计数） */
    private Long userCount;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
