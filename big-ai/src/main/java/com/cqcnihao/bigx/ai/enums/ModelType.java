package com.cqcnihao.bigx.ai.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 支持的模型类型（白名单）。
 * <p>前端只能传这里的 code，避免任意字符串导致的注入与配置绕过。</p>
 */
@Getter
@RequiredArgsConstructor
public enum ModelType {

    DEEPSEEK("deepseek", "DeepSeek（原生协议）"),
    GLM("glm", "智谱 GLM（OpenAI 兼容）"),
    QWEN("qwen", "通义千问（OpenAI 兼容）");

    private final String code;
    private final String description;

    public static ModelType fromCode(String code) {
        for (ModelType type : values()) {
            if (type.code.equalsIgnoreCase(code)) {
                return type;
            }
        }
        throw new IllegalArgumentException("不支持的模型: " + code
                + "，可选值: deepseek / glm / qwen");
    }
}
