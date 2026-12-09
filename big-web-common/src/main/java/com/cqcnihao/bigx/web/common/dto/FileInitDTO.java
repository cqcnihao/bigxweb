package com.cqcnihao.bigx.web.common.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

/** 分片上传初始化请求。 */
@Data
@Schema(description = "文件分片上传初始化请求")
public class FileInitDTO {

    @NotBlank(message = "文件名不能为空")
    @Schema(description = "原始文件名")
    private String fileName;

    @NotNull(message = "文件大小不能为空")
    @Min(value = 1, message = "文件大小必须大于 0")
    private Long fileSize;

    @NotNull(message = "分片大小不能为空")
    @Min(value = 65536, message = "分片大小不能小于 64KB")
    @Max(value = 10485760, message = "分片大小不能大于 10MB")
    @Schema(description = "每片字节数，建议 1~5MB")
    private Integer chunkSize;

    @NotBlank(message = "文件 MD5 不能为空")
    @Pattern(regexp = "[0-9a-fA-F]{32}", message = "文件 MD5 必须为 32 位十六进制字符串")
    @Schema(description = "整文件 MD5（32 位 hex，用于秒传与断点续传判定）")
    private String md5;
}
