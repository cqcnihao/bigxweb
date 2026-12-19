package com.cqcnihao.bigx.flowjet.client;

import com.cqcnihao.bigx.flowjet.client.kafka.JetDeadLetterStore;
import com.cqcnihao.bigx.flowjet.client.kafka.JetKafkaDeadEventReceiver;
import com.cqcnihao.bigx.flowjet.client.kafka.JetKafkaProcessEventReceiver;
import com.cqcnihao.bigx.flowjet.common.db.JdbcHelper;
import com.cqcnihao.bigx.flowjet.core.db.JetBizDao;
import com.cqcnihao.bigx.flowjet.core.messaging.DefaultApprovalStatusNotify;
import com.cqcnihao.bigx.flowjet.core.spi.ApprovalStatusNotify;
import com.cqcnihao.bigx.flowjet.core.spi.FlowBillService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.AutoConfigureAfter;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.kafka.annotation.EnableKafka;

import javax.sql.DataSource;
import java.util.List;

/**
 * event-type=kafka 时装配 Kafka 接收链路。
 * 标注 @EnableKafka：Spring Boot 不会自动开启 @KafkaListener 注解处理，
 * 缺它时 below 监听器 Bean 只是普通 Bean，消费完全不会启动。
 */
@AutoConfiguration
@AutoConfigureAfter(name = "com.cqcnihao.bigx.flowjet.server.FlowJetAutoConfiguration")
@ConditionalOnProperty(prefix = "flowable-jet.client", name = "event-type", havingValue = "kafka")
@EnableKafka
public class JetClientReceiverConfiguration {

    @Bean
    @ConditionalOnMissingBean
    public JdbcHelper flowJetJdbcHelper(DataSource dataSource) { return new JdbcHelper(dataSource); }

    @Bean
    @ConditionalOnMissingBean
    public JetBizDao flowJetBizDao(JdbcHelper jdbcHelper) { return new JetBizDao(jdbcHelper); }

    @Bean
    @ConditionalOnMissingBean
    public ApprovalStatusNotify approvalStatusNotify(JetBizDao dao, ObjectProvider<FlowBillService> bills) {
        List<FlowBillService> services = bills.orderedStream().toList();
        return new DefaultApprovalStatusNotify(dao, services);
    }

    @Bean
    @ConditionalOnMissingBean
    public JetDeadLetterStore jetDeadLetterStore(DataSource dataSource) { return new JetDeadLetterStore(dataSource); }

    @Bean
    @ConditionalOnMissingBean
    public JetKafkaProcessEventReceiver jetKafkaProcessEventReceiver(ObjectProvider<ObjectMapper> mapper,
                                                                     ApprovalStatusNotify notify,
                                                                     JetDeadLetterStore deadLetterStore) {
        return new JetKafkaProcessEventReceiver(mapper.getIfAvailable(ObjectMapper::new), notify, deadLetterStore);
    }

    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnProperty(prefix = "flowable-jet.client", name = "event-dead-enabled", havingValue = "true")
    public JetKafkaDeadEventReceiver jetKafkaDeadEventReceiver(JetDeadLetterStore store) {
        return new JetKafkaDeadEventReceiver(store);
    }
}
