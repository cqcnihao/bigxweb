package com.cqcnihao.bigx.flowjet.core.spi;

import com.cqcnihao.bigx.flowjet.common.event.ProcessStatusChangedEvent;

/** 业务方唯一需要实现的通知接口（客户端 starter 的入口）。 */
public interface ApprovalStatusNotify {
    void notify(ProcessStatusChangedEvent event);
}
