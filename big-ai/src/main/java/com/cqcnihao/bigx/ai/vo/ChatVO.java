package com.cqcnihao.bigx.ai.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * AI 对话响应（同步接口）。
 */
@Data
@Schema(description = "AI 对话响应")
public class ChatVO {

    @Schema(description = "模型回复内容")
    private String content;

    @Schema(description = "实际使用的模型标识", example = "deepseek")
    private String model;
}
