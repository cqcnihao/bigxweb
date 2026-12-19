package com.cqcnihao.bigx.flowjet.client.kafka;

import com.cqcnihao.bigx.flowjet.client.kafka.JetDeadLetterStore;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;

/** DLT 死信接收：按 (topic,partition,offset) 唯一键入库，可查询补偿。 */
@Slf4j
public class JetKafkaDeadEventReceiver {

    private final JetDeadLetterStore store;

    public JetKafkaDeadEventReceiver(JetDeadLetterStore store) { this.store = store; }

    @KafkaListener(topics = "${flowable-jet.client.event-dead-topic:flow_jet_msg_dlt}",
            groupId = "${flowable-jet.client.event-dead-group:flowable-jet-client-dlt}")
    public void receive(ConsumerRecord<String, String> record) {
        store.save(record.topic(), record.partition(), record.offset(), record.key(), record.value());
        log.warn("[flow-jet-client] 收到死信 topic={} partition={} offset={}",
                record.topic(), record.partition(), record.offset());
    }
}
