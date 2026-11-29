package com.cqcnihao.bigx.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

@Data
public class DeptDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long deptId;

    private Long parentId;

    @NotBlank(message = "部门名称不能为空")
    @Size(max = 128, message = "部门名称长度不能超过 128 位")
    private String deptName;

    @NotBlank(message = "部门编码不能为空")
    @Size(max = 64, message = "部门编码长度不能超过 64 位")
    private String deptCode;

    private String leader;

    private String phone;

    private String email;

    private Integer sort;

    private Integer status;

    /** 数据权限:1-全部 2-本部门 3-仅本人 */
    private Integer dataScope;
}