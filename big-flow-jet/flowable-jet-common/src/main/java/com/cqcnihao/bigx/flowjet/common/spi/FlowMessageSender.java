package com.cqcnihao.bigx.flowjet.common.spi;

import com.cqcnihao.bigx.flowjet.common.event.ProcessStatusChangedEvent;

/** 消息投递 SPI：进程内事件或 Kafka，由 starter 按 flowable-jet.event-type 选择实现。 */
public interface FlowMessageSender {
    void send(ProcessStatusChangedEvent event);
}
