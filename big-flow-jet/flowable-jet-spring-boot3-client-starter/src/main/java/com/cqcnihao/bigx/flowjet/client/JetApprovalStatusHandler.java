package com.cqcnihao.bigx.flowjet.client;

/** 业务方唯一需要实现的接口：接收审批状态变更。 */
public interface JetApprovalStatusHandler {

    /** 由框架保证同一 eventId 只回调一次（幂等表去重）。 */
    void onApprovalStatusChanged(ApprovalStatusEvent event);
}
