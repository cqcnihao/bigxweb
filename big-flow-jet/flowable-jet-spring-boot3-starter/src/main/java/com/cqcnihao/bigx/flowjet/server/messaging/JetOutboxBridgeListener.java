package com.cqcnihao.bigx.flowjet.server.messaging;

import com.cqcnihao.bigx.flowjet.common.event.ProcessStatusChangedEvent;
import com.cqcnihao.bigx.flowjet.server.JetProperties;
import com.cqcnihao.bigx.flowjet.server.event.ApprovalStatusEvent;
import com.cqcnihao.bigx.flowjet.server.event.JetOutboxStore;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;

/**
 * 打通 event-type=default 的事件闭环：进程内事件 → 本地 outbox → HTTP 投递客户端。
 * 无此监听器时，core 链发出的 ProcessStatusChangedEvent 无消费者，跨进程业务状态不会回写。
 * 由 FlowJetAutoConfiguration 以 @Bean 注册（default 模式）。
 */
@Slf4j
public class JetOutboxBridgeListener {

    private final JetOutboxStore outbox;
    private final JetProperties properties;

    public JetOutboxBridgeListener(JetOutboxStore outbox, JetProperties properties) {
        this.outbox = outbox;
        this.properties = properties;
    }

    @EventListener
    public void on(ProcessStatusChangedEvent event) {
        outbox.publish(ApprovalStatusEvent.fromProcessStatusChanged(event, "system", "system"),
                properties.getClientBaseUrl());
        log.debug("[flow-jet] 进程内事件已桥接到 outbox: {}", event.msgId());
    }
}
