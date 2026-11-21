package com.cqcnihao.bigx.auth.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

@Data
public class DictDataDTO {

    private Long id;

    @NotBlank(message = "dictCode 不能为空")
    private String dictCode;

    @NotBlank(message = "itemCode 不能为空")
    @Size(max = 64, message = "itemCode 最多 64 字符")
    private String itemCode;

    @Size(max = 64, message = "itemValue 最多 64 字符")
    private String itemValue;

    @NotBlank(message = "label（默认中文）不能为空")
    @Size(max = 128, message = "label 最多 128 字符")
    private String label;

    @Size(max = 32, message = "color 最多 32 字符")
    private String color;

    @Size(max = 64, message = "icon 最多 64 字符")
    private String icon;

    @Size(max = 255, message = "remark 最多 255 字符")
    private String remark;

    private Integer sort = 0;

    private Integer status = 1;

    @Valid
    private List<LangEntry> translations;

    @Data
    public static class LangEntry {
        private Long id;

        @NotBlank(message = "langCode 不能为空")
        @Pattern(regexp = "^[a-z]{2}-[A-Z]{2}$", message = "langCode 格式必须为 xx-XX，如 zh-CN")
        private String langCode;

        @NotBlank(message = "translation label 不能为空")
        @Size(max = 128, message = "translation label 最多 128 字符")
        private String label;
    }
}
