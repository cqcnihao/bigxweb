package com.cqcnihao.bigx.flowjet.common.event;

/** 审批终态码，与上游约定保持一致。 */
public enum ProcessStatusEnum {
    PASS(2), BACK(3), CANCEL(4), RETURN(5);

    private final int code;

    ProcessStatusEnum(int code) { this.code = code; }

    public int code() { return code; }

    public static ProcessStatusEnum of(int code) {
        for (ProcessStatusEnum value : values()) {
            if (value.code == code) {
                return value;
            }
        }
        throw new IllegalArgumentException("未知审批状态: " + code);
    }
}
