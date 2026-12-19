package com.cqcnihao.bigx.flowjet.server.support;

/** 统一返回体；与宿主工程 Result 同形，避免 starter 反向依赖业务工程。 */
public record JetResponse<T>(boolean success, String code, String message, T data, long timestamp) {

    public static <T> JetResponse<T> ok(T data) {
        return new JetResponse<>(true, "0", "ok", data, System.currentTimeMillis());
    }

    public static <T> JetResponse<T> fail(String code, String message) {
        return new JetResponse<>(false, code, message, null, System.currentTimeMillis());
    }
}
