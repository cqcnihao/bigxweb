package com.cqcnihao.bigx.flowjet.client.kafka;

import com.cqcnihao.bigx.flowjet.common.event.ProcessStatusChangedEvent;
import com.cqcnihao.bigx.flowjet.core.spi.ApprovalStatusNotify;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;

/**
 * Kafka 接收审批状态变更；幂等由 DefaultApprovalStatusNotify 按 msgId 保证。
 * 处理失败先按 (topic,partition,offset) 落死信表再抛出触发 Kafka 重试；
 * 后续重试成功则删除该死信占位，最终仍失败的行保留在 jet_flow_dead_letter 供补偿。
 */
@Slf4j
public class JetKafkaProcessEventReceiver {

    private final ObjectMapper mapper;
    private final ApprovalStatusNotify notify;
    private final JetDeadLetterStore deadLetterStore;

    public JetKafkaProcessEventReceiver(ObjectMapper mapper, ApprovalStatusNotify notify,
                                        JetDeadLetterStore deadLetterStore) {
        this.mapper = mapper;
        this.notify = notify;
        this.deadLetterStore = deadLetterStore;
    }

    @KafkaListener(topics = "${flowable-jet.client.topic:flow_jet_msg}",
            groupId = "${flowable-jet.client.consumer-group:flowable-jet-client}")
    public void receive(ConsumerRecord<String, String> record) {
        try {
            ProcessStatusChangedEvent event = mapper.readValue(record.value(), ProcessStatusChangedEvent.class);
            notify.notify(event);
            if (deadLetterStore != null) {
                deadLetterStore.delete(record.topic(), record.partition(), record.offset());
            }
        } catch (Exception e) {
            if (deadLetterStore != null) {
                try {
                    deadLetterStore.save(record.topic(), record.partition(), record.offset(),
                            record.key(), record.value());
                } catch (Exception saveError) {
                    log.error("[flow-jet-client] 死信落库失败 topic={} offset={}",
                            record.topic(), record.offset(), saveError);
                }
            }
            log.error("[flow-jet-client] Kafka 事件处理失败 topic={} offset={}",
                    record.topic(), record.offset(), e);
            throw new IllegalStateException("审批事件处理失败", e);
        }
    }
}
