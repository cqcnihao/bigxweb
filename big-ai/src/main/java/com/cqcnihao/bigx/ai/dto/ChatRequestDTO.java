package com.cqcnihao.bigx.ai.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * AI 对话请求。
 */
@Data
@Schema(description = "AI 对话请求")
public class ChatRequestDTO {

    @Schema(description = "用户提问", requiredMode = Schema.RequiredMode.REQUIRED, example = "用一句话介绍 Spring AI")
    @NotBlank(message = "提问内容不能为空")
    @Size(max = 8000, message = "提问内容不能超过 8000 字符")
    private String message;

    @Schema(description = "模型标识：deepseek / glm / qwen", example = "deepseek")
    @NotBlank(message = "模型标识不能为空")
    private String model;
}
