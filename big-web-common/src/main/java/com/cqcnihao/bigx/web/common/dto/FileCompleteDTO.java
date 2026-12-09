package com.cqcnihao.bigx.web.common.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/** 合并分片请求。 */
@Data
@Schema(description = "分片合并请求")
public class FileCompleteDTO {

    @NotBlank(message = "uploadId 不能为空")
    @Schema(description = "上传批次号（init 返回）")
    private String uploadId;
}
