package com.cqcnihao.bigx.web.common.util;

import tools.jackson.databind.ObjectMapper;

/**
 * 公共 JSON 工具（Q5）
 * <p>
 * 统一 ObjectMapper 实例：优先复用 Spring 容器中的 ObjectMapper（由
 * {@link SharedObjectMapperInitializer} 在容器启动时注入），
 * 容器不可用时兜底使用一份静态共享实例，避免各处重复 {@code new ObjectMapper()}。
 *
 * @author bigweb
 */
public final class JsonUtil {

    /** 兜底共享实例（容器可用时会被容器实例覆盖） */
    private static volatile ObjectMapper shared = new ObjectMapper();

    private JsonUtil() {
    }

    /**
     * 获取共享 ObjectMapper 实例
     */
    public static ObjectMapper getShared() {
        return shared;
    }

    /**
     * 注入共享 ObjectMapper 实例（容器启动时调用，null 忽略）
     */
    public static void setShared(ObjectMapper objectMapper) {
        if (objectMapper != null) {
            shared = objectMapper;
        }
    }

    /**
     * 序列化为 JSON 字符串；失败时退回 {@code toString()}，不抛出异常
     */
    public static String toJson(Object obj) {
        if (obj == null) {
            return null;
        }
        try {
            return shared.writeValueAsString(obj);
        } catch (Exception e) {
            return obj.toString();
        }
    }
}
