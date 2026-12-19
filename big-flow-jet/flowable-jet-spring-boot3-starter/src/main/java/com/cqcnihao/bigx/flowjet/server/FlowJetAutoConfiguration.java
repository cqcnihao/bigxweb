package com.cqcnihao.bigx.flowjet.server;

import com.cqcnihao.bigx.flowjet.common.FlowUser;
import com.cqcnihao.bigx.flowjet.common.db.JdbcHelper;
import com.cqcnihao.bigx.flowjet.common.spi.FlowMessageSender;
import com.cqcnihao.bigx.flowjet.core.db.JetBizDao;
import com.cqcnihao.bigx.flowjet.core.messaging.JetFlowMsgSendService;
import com.cqcnihao.bigx.flowjet.core.service.JetFlowConfigService;
import com.cqcnihao.bigx.flowjet.core.service.JetFlowModelService;
import com.cqcnihao.bigx.flowjet.core.service.JetFlowTaskService;
import com.cqcnihao.bigx.flowjet.core.service.JetWorkGroupService;
import com.cqcnihao.bigx.flowjet.core.spi.FlowIdGenerator;
import com.cqcnihao.bigx.flowjet.core.spi.UserFindProvider;
import com.cqcnihao.bigx.flowjet.server.api.JetConfigApiController;
import com.cqcnihao.bigx.flowjet.server.api.JetDefApiController;
import com.cqcnihao.bigx.flowjet.server.api.JetGroupApiController;
import com.cqcnihao.bigx.flowjet.server.api.JetTaskApiController;
import com.cqcnihao.bigx.flowjet.server.config.JetEngineConfiguration;
import com.cqcnihao.bigx.flowjet.server.messaging.JetFeignEventMessageSender;
import com.cqcnihao.bigx.flowjet.server.messaging.JetOutboxBridgeListener;
import com.cqcnihao.bigx.flowjet.server.controller.JetEventAdminController;
import com.cqcnihao.bigx.flowjet.server.controller.JetModelController;
import com.cqcnihao.bigx.flowjet.server.controller.JetProcessController;
import com.cqcnihao.bigx.flowjet.server.controller.JetTaskController;
import com.cqcnihao.bigx.flowjet.server.event.JetEventDispatcher;
import com.cqcnihao.bigx.flowjet.server.event.JetOutboxStore;
import com.cqcnihao.bigx.flowjet.server.messaging.JetApplicationEventMessageSender;
import com.cqcnihao.bigx.flowjet.server.messaging.JetFlowRetryTask;
import com.cqcnihao.bigx.flowjet.server.messaging.JetKafkaEventMessageSender;
import com.cqcnihao.bigx.flowjet.server.service.JetApprovalService;
import com.cqcnihao.bigx.flowjet.server.service.JetModelService;
import com.cqcnihao.bigx.flowjet.server.service.JetProcessService;
import com.cqcnihao.bigx.flowjet.server.support.JetApiGuard;
import com.cqcnihao.bigx.flowjet.server.support.JetApiExceptionHandler;
import com.cqcnihao.bigx.flowjet.server.support.JetExceptionHandler;
import com.cqcnihao.bigx.flowjet.server.support.JetHmacFilter;
import com.cqcnihao.bigx.flowjet.server.support.JetIdentityFilter;
import com.cqcnihao.bigx.flowjet.server.support.JetJdbcHelper;
import com.cqcnihao.bigx.flowjet.server.support.JetSignFilter;
import com.cqcnihao.bigx.flowjet.server.support.JetSupplierUserFilter;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.scheduling.annotation.EnableScheduling;

import javax.sql.DataSource;
import java.util.UUID;
import java.util.function.Supplier;

/** 服务端 starter 唯一装配入口；接入方只需引依赖 + 执行 schema.sql。 */
@AutoConfiguration
@ConditionalOnClass(name = "org.flowable.engine.ProcessEngine")
@ConditionalOnProperty(prefix = "flowable-jet", name = "enabled", matchIfMissing = true)
@EnableConfigurationProperties({JetProperties.class, JetEngineConfiguration.class})
@EnableScheduling
@Import({JetExceptionHandler.class, JetApiExceptionHandler.class, FlowJetAutoConfiguration.JetWebControllers.class})
public class FlowJetAutoConfiguration {

    /** web-enabled=false 时只关闭自带的 REST 控制器，核心服务与事件补偿仍可用。 */
    @org.springframework.context.annotation.Configuration(proxyBeanMethods = false)
    @ConditionalOnProperty(prefix = "flowable-jet", name = "web-enabled", havingValue = "true", matchIfMissing = true)
    @Import({JetModelController.class, JetProcessController.class, JetTaskController.class,
            JetEventAdminController.class, JetDefApiController.class, JetTaskApiController.class,
            JetConfigApiController.class, JetGroupApiController.class})
    static class JetWebControllers {
    }

    @Bean
    @ConditionalOnMissingBean
    public JetJdbcHelper jetJdbcHelper(DataSource dataSource) {
        return new JetJdbcHelper(dataSource);
    }

    @Bean
    @ConditionalOnMissingBean
    public JdbcHelper jdbcHelper(DataSource dataSource) {
        return new JdbcHelper(dataSource);
    }

    @Bean
    @ConditionalOnMissingBean
    public JetOutboxStore jetOutboxStore(JetJdbcHelper jdbcHelper, ObjectProvider<ObjectMapper> mapperProvider) {
        return new JetOutboxStore(jdbcHelper, mapperProvider.getIfAvailable(ObjectMapper::new));
    }

    @Bean
    @ConditionalOnMissingBean
    public JetEventDispatcher jetEventDispatcher(JetProperties properties, JetOutboxStore outbox) {
        return new JetEventDispatcher(properties, outbox);
    }

    @Bean
    @ConditionalOnMissingBean
    public JetBizDao jetBizDao(JdbcHelper jdbcHelper, JetProperties properties) {
        JetBizDao dao = new JetBizDao(jdbcHelper);
        dao.setTenantEnabled(properties.isTenantEnabled());
        return dao;
    }

    @Bean
    @ConditionalOnMissingBean
    public FlowIdGenerator flowIdGenerator() {
        return () -> UUID.randomUUID().toString();
    }

    @Bean
    @ConditionalOnMissingBean(FlowMessageSender.class)
    @ConditionalOnProperty(prefix = "flowable-jet", name = "event-type", havingValue = "kafka")
    public FlowMessageSender kafkaMessageSender(JetProperties properties,
                                                ObjectProvider<org.springframework.kafka.core.KafkaTemplate<String, Object>> templates) {
        org.springframework.kafka.core.KafkaTemplate<String, Object> template = templates.getIfAvailable();
        if (template == null) {
            throw new IllegalStateException("event-type=kafka 但未发现 KafkaTemplate Bean");
        }
        return new JetKafkaEventMessageSender(template, properties.getTopic());
    }

    @Bean
    @ConditionalOnMissingBean(FlowMessageSender.class)
    @ConditionalOnClass(name = "com.cqcnihao.bigx.flowjet.common.feign.BizFlowFeign")
    @ConditionalOnProperty(prefix = "flowable-jet", name = "event-type", havingValue = "feign")
    public FlowMessageSender feignEventMessageSender(
            com.cqcnihao.bigx.flowjet.common.feign.BizFlowFeign feign,
            JetProperties properties, ObjectProvider<ObjectMapper> mapperProvider) {
        return new JetFeignEventMessageSender(feign, properties, mapperProvider.getIfAvailable(ObjectMapper::new));
    }

    @Bean
    @ConditionalOnMissingBean(FlowMessageSender.class)
    @ConditionalOnExpression("'${flowable-jet.event-type:default}' != 'kafka' and '${flowable-jet.event-type:default}' != 'feign'")
    public FlowMessageSender applicationEventMessageSender(ApplicationEventPublisher publisher) {
        return new JetApplicationEventMessageSender(publisher);
    }

    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnExpression("'${flowable-jet.event-type:default}' != 'kafka' and '${flowable-jet.event-type:default}' != 'feign'")
    public JetOutboxBridgeListener jetOutboxBridgeListener(JetOutboxStore outbox, JetProperties properties) {
        return new JetOutboxBridgeListener(outbox, properties);
    }

    @Bean
    @ConditionalOnMissingBean
    public JetFlowMsgSendService jetFlowMsgSendService(JetBizDao dao, FlowMessageSender sender,
                                                       ObjectProvider<ObjectMapper> mapperProvider,
                                                       JetProperties properties) {
        return new JetFlowMsgSendService(dao, sender, mapperProvider.getIfAvailable(ObjectMapper::new),
                properties.getTopic(), properties.getMaxRetry());
    }

    @Bean
    @ConditionalOnMissingBean
    public JetFlowRetryTask jetFlowRetryTask(JetFlowMsgSendService messenger, JetProperties properties) {
        return new JetFlowRetryTask(messenger, properties.getRetryBatchSize());
    }

    @Bean
    @ConditionalOnMissingBean
    public JetFlowModelService jetFlowModelService(org.flowable.engine.RepositoryService repositoryService,
                                                   org.flowable.engine.RuntimeService runtimeService,
                                                   org.flowable.engine.HistoryService historyService,
                                                   JetBizDao dao) {
        return new JetFlowModelService(repositoryService, runtimeService, historyService, dao);
    }

    @Bean
    @ConditionalOnMissingBean
    public JetFlowTaskService jetFlowTaskService(org.flowable.engine.TaskService taskService,
                                                 org.flowable.engine.RuntimeService runtimeService,
                                                 org.flowable.engine.RepositoryService repositoryService,
                                                 org.flowable.engine.HistoryService historyService,
                                                 JetBizDao dao, JetFlowMsgSendService messenger, JetProperties properties) {
        JetFlowTaskService service = new JetFlowTaskService(taskService, runtimeService, repositoryService,
                historyService, dao, messenger);
        service.setUrgeIntervalMinutes(properties.getUrgeInterval());
        return service;
    }

    @Bean
    @ConditionalOnMissingBean
    public JetApiGuard jetApiGuard(JetProperties properties, JetFlowTaskService taskService) {
        return new JetApiGuard(properties, taskService);
    }

    @Bean
    @ConditionalOnMissingBean
    public JetFlowConfigService jetFlowConfigService(JetBizDao dao) {
        return new JetFlowConfigService(dao);
    }

    @Bean
    @ConditionalOnMissingBean
    public JetWorkGroupService jetWorkGroupService(JetBizDao dao, ObjectProvider<UserFindProvider> provider) {
        return new JetWorkGroupService(dao, provider.getIfAvailable());
    }

    @Bean
    @ConditionalOnMissingBean
    public JetModelService jetModelService(JetJdbcHelper jdbcHelper,
                                           org.flowable.engine.RepositoryService repositoryService,
                                           JetProperties properties) {
        return new JetModelService(jdbcHelper, repositoryService, properties);
    }

    @Bean
    @ConditionalOnMissingBean
    public JetProcessService jetProcessService(org.flowable.engine.RuntimeService runtimeService,
                                               org.flowable.engine.TaskService taskService,
                                               org.flowable.engine.HistoryService historyService,
                                               JetBizDao dao, JetModelService modelService, JetOutboxStore outbox,
                                               JetProperties properties) {
        return new JetProcessService(runtimeService, taskService, historyService, dao, modelService, outbox, properties);
    }

    @Bean
    @ConditionalOnMissingBean
    public JetApprovalService jetApprovalService(org.flowable.engine.TaskService taskService,
                                                 org.flowable.engine.RuntimeService runtimeService,
                                                 org.flowable.engine.HistoryService historyService,
                                                 org.flowable.engine.RepositoryService repositoryService,
                                                 JetProcessService processService, JetOutboxStore outbox) {
        return new JetApprovalService(taskService, runtimeService, historyService, repositoryService,
                processService, outbox);
    }

    @Bean
    @ConditionalOnMissingBean(name = "jetSignFilter")
    public FilterRegistrationBean<JetSignFilter> jetSignFilter(
            JetProperties properties, ObjectProvider<com.cqcnihao.bigx.flowjet.core.spi.AppSecretProvider> secretProvider) {
        FilterRegistrationBean<JetSignFilter> registration = new FilterRegistrationBean<>();
        registration.setFilter(new JetSignFilter(properties, secretProvider));
        registration.addUrlPatterns("/flow-jet/*", "/flow_jet/*");
        registration.setOrder(4);
        return registration;
    }

    @Bean
    @ConditionalOnMissingBean(name = "jetIdentityFilter")
    public FilterRegistrationBean<JetIdentityFilter> jetIdentityFilter(JetProperties properties) {
        FilterRegistrationBean<JetIdentityFilter> registration = new FilterRegistrationBean<>();
        registration.setFilter(new JetIdentityFilter(properties));
        registration.addUrlPatterns("/flow-jet/*", "/flow_jet/*");
        registration.setOrder(10);
        return registration;
    }

    @Bean
    @ConditionalOnMissingBean(name = "jetSupplierUserFilter")
    public FilterRegistrationBean<JetSupplierUserFilter> jetSupplierUserFilter(
            ObjectProvider<Supplier<FlowUser>> supplierProvider) {
        FilterRegistrationBean<JetSupplierUserFilter> registration = new FilterRegistrationBean<>();
        registration.setFilter(new JetSupplierUserFilter(supplierProvider));
        registration.addUrlPatterns("/flow-jet/*", "/flow_jet/*");
        registration.setOrder(11);
        return registration;
    }

    @Bean
    @ConditionalOnMissingBean(name = "jetHmacFilter")
    public FilterRegistrationBean<JetHmacFilter> jetHmacFilter(JetProperties properties) {
        FilterRegistrationBean<JetHmacFilter> registration = new FilterRegistrationBean<>();
        registration.setFilter(new JetHmacFilter(properties));
        registration.addUrlPatterns("/flow-jet/*", "/flow_jet/*");
        registration.setOrder(5);
        return registration;
    }
}
