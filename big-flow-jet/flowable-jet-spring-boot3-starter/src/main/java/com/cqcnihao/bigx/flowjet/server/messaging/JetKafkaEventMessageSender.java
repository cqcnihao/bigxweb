package com.cqcnihao.bigx.flowjet.server.messaging;

import com.cqcnihao.bigx.flowjet.common.event.ProcessStatusChangedEvent;
import com.cqcnihao.bigx.flowjet.common.spi.FlowMessageSender;
import org.springframework.kafka.core.KafkaTemplate;

/** event-type=kafka：topic 由配置指定，分区 key 取 bizType（保证同业务有序）。 */
public class JetKafkaEventMessageSender implements FlowMessageSender {

    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final String topic;

    public JetKafkaEventMessageSender(KafkaTemplate<String, Object> kafkaTemplate, String topic) {
        this.kafkaTemplate = kafkaTemplate;
        this.topic = topic;
    }

    @Override
    public void send(ProcessStatusChangedEvent event) {
        String key = event.bizType() == null || event.bizType().isBlank() ? event.processInstanceId() : event.bizType();
        kafkaTemplate.send(topic, key, event).join();
    }
}
