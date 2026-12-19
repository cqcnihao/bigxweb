package com.cqcnihao.bigx.flowjet.core.spi;

/** 业务单据回调；按 bizType 匹配实现，在事务内更新单据。 */
public interface FlowBillService {

    /** 该实现负责的业务类型。 */
    String bizType();

    default void onProcessApproved(String bizId, String bizType, String comment) {}

    default void onProcessRejected(String bizId, String bizType, String comment) {}

    default void onProcessCancelled(String bizId, String bizType, String comment) {}

    default void onProcessReturned(String bizId, String bizType, String comment) {}
}
