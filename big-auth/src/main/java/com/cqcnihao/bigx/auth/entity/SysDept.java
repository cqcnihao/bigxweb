package com.cqcnihao.bigx.auth.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

@Data
@TableName("sys_dept")
public class SysDept implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long parentId;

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

    private LocalDateTime updateTime;
}