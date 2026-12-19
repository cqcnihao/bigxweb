package com.cqcnihao.bigx.flowjet.common;

/** 业务异常；code 与 JetRt 的 code 对应。 */
public class JetBizException extends RuntimeException {

    private final int code;

    public JetBizException(int code, String message) {
        super(message);
        this.code = code;
    }

    public int code() {
        return code;
    }

    public static JetBizException of(String format, Object... args) {
        return new JetBizException(-1, String.format(format, args));
    }
}
