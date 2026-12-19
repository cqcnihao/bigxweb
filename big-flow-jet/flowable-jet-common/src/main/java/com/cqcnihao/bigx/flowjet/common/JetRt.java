package com.cqcnihao.bigx.flowjet.common;

/** 统一返回体：code=0 成功，非 0 失败。 */
public record JetRt<T>(int code, String msg, T data, long timestamp) {

    public static <T> JetRt<T> ok(T data) {
        return new JetRt<>(0, "ok", data, System.currentTimeMillis());
    }

    public static <T> JetRt<T> ok() {
        return ok(null);
    }

    public static <T> JetRt<T> fail(int code, String msg) {
        return new JetRt<>(code, msg, null, System.currentTimeMillis());
    }
}
