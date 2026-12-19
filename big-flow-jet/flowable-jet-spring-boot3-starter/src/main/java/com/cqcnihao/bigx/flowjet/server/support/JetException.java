package com.cqcnihao.bigx.flowjet.server.support;

/** 业务边界异常：服务层拦截非法操作后抛出，由 Controller 转为 JetResponse。 */
public class JetException extends RuntimeException {

    private final String code;

    public JetException(String code, String message) {
        super(message);
        this.code = code;
    }

    public String code() {
        return code;
    }
}
