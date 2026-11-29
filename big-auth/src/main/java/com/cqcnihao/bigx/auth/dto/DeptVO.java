package com.cqcnihao.bigx.auth.dto;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

@Data
public class DeptVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long deptId;

    private Long parentId;

    private String parentName;

    private String deptName;

    private String deptCode;

    private String leader;

    private String phone;

    private String email;

    private Integer sort;

    private Integer status;

    /** 数据权限:1-全部 2-本部门 3-仅本人 */
    private Integer dataScope;

    private LocalDateTime createTime;

    private List<DeptVO> children;
}