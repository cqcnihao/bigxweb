package com.cqcnihao.bigx.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class DictTypeDTO {

    private Long id;

    @NotBlank(message = "dictCode 不能为空")
    @Pattern(regexp = "^[A-Za-z][A-Za-z0-9_]{2,47}$", message = "dictCode 必须小写字母开头，仅含小写字母/数字/下划线，长度 3-48")
    private String dictCode;

    @NotBlank(message = "dictName 不能为空")
    @Size(max = 64, message = "dictName 最多 64 字符")
    private String dictName;

    @Size(max = 255, message = "remark 最多 255 字符")
    private String remark;

    private Integer sort = 0;

    private Integer status = 1;
}
