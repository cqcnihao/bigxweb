package com.cqcnihao.bigx.flowjet.server.support;

import java.util.Map;

/** API 入参读取助手；所有 endpoint 统一走 Map body，避免 starter 反向依赖 DTO 模块。 */
public final class JetApi {

    private JetApi() {}

    public static String str(Map<String, Object> body, String key) {
        Object value = body == null ? null : body.get(key);
        return value == null ? null : String.valueOf(value);
    }

    public static String str(Map<String, Object> body, String key, String fallback) {
        String value = str(body, key);
        return value == null || value.isBlank() ? fallback : value;
    }

    public static int integer(Map<String, Object> body, String key, int fallback) {
        Object value = body == null ? null : body.get(key);
        if (value == null) return fallback;
        try {
            return Integer.parseInt(String.valueOf(value).trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    @SuppressWarnings("unchecked")
    public static Map<String, Object> vars(Map<String, Object> body) {
        if (body == null || !(body.get("variables") instanceof Map<?, ?> map)) {
            return Map.of();
        }
        return (Map<String, Object>) map;
    }

    /**
     * 当前操作人：请求上下文身份优先（由 JetIdentityFilter 从请求头写入，或 JetSupplierUserFilter
     * 从接入方 Supplier&lt;FlowUser&gt; Bean 写入），上下文缺失时才回退 body 的 userId
     * （兼容未开启鉴权的演示），再缺失为 system。
     * 避免 body 里的 userId 覆盖已认证身份造成冒充。
     */
    public static String currentUser(Map<String, Object> body) {
        String current = JetIdentityResolver.currentUserId();
        if (current != null) {
            return current;
        }
        String fromBody = str(body, "userId");
        return fromBody == null || fromBody.isBlank() ? "system" : fromBody;
    }
}
