package com.cqcnihao.bigx.flowjet.server.messaging;

import com.cqcnihao.bigx.flowjet.common.event.ProcessStatusChangedEvent;
import com.cqcnihao.bigx.flowjet.common.feign.BizFlowFeign;
import com.cqcnihao.bigx.flowjet.common.spi.FlowMessageSender;
import com.cqcnihao.bigx.flowjet.server.JetProperties;
import com.cqcnihao.bigx.flowjet.server.event.ApprovalStatusEvent;
import com.cqcnihao.bigx.flowjet.server.support.JetHmac;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * event-type=feign：用 common 的 BizFlowFeign 契约把事件 POST 到业务端，
 * 与 JDK HttpClient outbox 共用签名头约定，便于接入方替换投递实现。
 */
public class JetFeignEventMessageSender implements FlowMessageSender {

    private final BizFlowFeign feign;
    private final JetProperties properties;
    private final ObjectMapper mapper;

    public JetFeignEventMessageSender(BizFlowFeign feign, JetProperties properties, ObjectMapper mapper) {
        this.feign = feign;
        this.properties = properties;
        this.mapper = mapper;
    }

    @Override
    public void send(ProcessStatusChangedEvent event) {
        // 与 default/outbox 通道发送同一结构，客户端只认 ApprovalStatusEvent（eventId/eventType/...）
        ApprovalStatusEvent approvalEvent =
                ApprovalStatusEvent.fromProcessStatusChanged(event, "system", "system");
        String payload;
        try {
            payload = mapper.writeValueAsString(approvalEvent);
        } catch (Exception e) {
            throw new IllegalStateException("事件序列化失败", e);
        }
        String timestamp = String.valueOf(System.currentTimeMillis());
        String signature = "";
        if (properties.isHmacEnabled()) {
            // 直接发送签名时使用的 JSON 原文，避免 Feign 再序列化 Map 导致字节不一致
            signature = JetHmac.sign(properties.getHmacSecret(), timestamp, payload);
        }
        feign.sendRaw(payload, timestamp, signature, event.msgId());
    }
}
