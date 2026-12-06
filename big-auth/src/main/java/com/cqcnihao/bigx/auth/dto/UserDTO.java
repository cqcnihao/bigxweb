package com.cqcnihao.bigx.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 用户管理请求体（新增 / 编辑共用，对齐前端 UserList.vue formData）
 */
@Data
public class UserDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 编辑时必填（前端新增时为 null） */
    private Long userId;

    @NotBlank(message = "用户名不能为空")
    @Size(min = 2, max = 32, message = "用户名长度 2-32 位")
    private String username;

    @Size(max = 64, message = "昵称长度不能超过 64 位")
    private String nickname;

    /** 新增必填；编辑时为空/null 表示不修改密码。空串归一化为 null，避免 @Size 校验命中 */
    private String password;

    private Long deptId;

    private String email;

    private String phone;

    /** 0-禁用 1-启用（前端为 null 时按 1 处理） */
    private Integer status;

    /** 岗位 ID 列表（sys_post.id；全量覆盖式落库转 post_code，null 表示本次不操作岗位） */
    private List<Long> postIds;
}