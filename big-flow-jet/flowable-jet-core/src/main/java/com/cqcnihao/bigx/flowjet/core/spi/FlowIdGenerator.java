package com.cqcnihao.bigx.flowjet.core.spi;

/** 消息 ID 生成器；默认 UUID，可由业务方覆盖。 */
public interface FlowIdGenerator {
    String next();
}
