package com.cqcnihao.bigx.flow.config;

import com.cqcnihao.bigx.flow.listener.FlowableTaskSyncListener;
import lombok.extern.slf4j.Slf4j;
import org.flowable.spring.SpringProcessEngineConfiguration;
import org.flowable.spring.boot.EngineConfigurationConfigurer;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Collections;
import java.util.List;

/**
 * Flowable 引擎配置
 *
 * 通过 EngineConfigurationConfigurer 在引擎构建前显式设置关键参数，
 * 确保配置不被 spring.config.import 优先级覆盖。
 *
 * @author bigweb
 */
@Slf4j
@Configuration
public class FlowableEngineConfig {

    @Autowired
    private FlowableTaskSyncListener flowableTaskSyncListener;

    @Bean
    public EngineConfigurationConfigurer<SpringProcessEngineConfiguration> processEngineConfigurer() {
        return configuration -> {
            // 启用安全的 BPMN XML 解析（防止 XML 炸弹攻击）
            configuration.setEnableSafeBpmnXml(true);

            // 注册全局事件监听器（任务创建/完成/流程结束自动同步到本地表）
            configuration.setEventListeners(List.of(flowableTaskSyncListener));

            // 彻底禁用 EventRegistry configurator（防止启动时初始化 EventRegistry 引擎）
            configuration.setEventRegistryConfigurator(null);

            log.info("Flowable引擎配置: 已启用安全BPMN XML解析，已注册全局任务同步监听器，已禁用EventRegistry");
        };
    }
}