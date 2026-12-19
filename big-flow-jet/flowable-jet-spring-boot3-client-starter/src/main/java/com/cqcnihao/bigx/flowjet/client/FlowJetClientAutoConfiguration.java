package com.cqcnihao.bigx.flowjet.client;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;

import javax.sql.DataSource;

/** 客户端 starter 装配入口；业务方引依赖 + 实现 JetApprovalStatusHandler 即可。 */
@AutoConfiguration
@ConditionalOnProperty(prefix = "flowable-jet.client", name = "enabled", matchIfMissing = true)
@EnableConfigurationProperties(FlowJetClientProperties.class)
@Import(JetEventReceiverController.class)
public class FlowJetClientAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    public JetReceivedEventStore jetReceivedEventStore(DataSource dataSource) {
        return new JetReceivedEventStore(dataSource);
    }
}
