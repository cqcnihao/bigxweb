package com.cqcnihao.bigx.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 岗位管理请求体（新增 / 编辑共用）。postCode 创建后不可修改（sys_user_post 以 code 关联，改码会断链）。
 */
@Data
public class PostDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 编辑时必填（前端新增时为 null） */
    private Long postId;

    @NotBlank(message = "岗位编码不能为空")
    @Pattern(regexp = "^[a-z][a-z0-9_-]{0,31}$", message = "岗位编码必须为小写字母开头的 1-32 位小写字母/数字/下划线/中划线")
    private String postCode;

    @NotBlank(message = "岗位名称不能为空")
    @Size(max = 64, message = "岗位名称长度不能超过 64 位")
    private String postName;

    private Integer sort;

    /** 0-禁用 1-启用（前端为 null 时按 1 处理） */
    private Integer status;

    @Size(max = 256, message = "备注长度不能超过 256 位")
    private String remark;
}
