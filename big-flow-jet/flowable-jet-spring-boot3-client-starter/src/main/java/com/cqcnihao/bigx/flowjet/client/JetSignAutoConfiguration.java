package com.cqcnihao.bigx.flowjet.client;

import com.cqcnihao.bigx.flowjet.client.support.JetSignInterceptor;
import feign.RequestInterceptor;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

/**
 * 客户端六段式签名自动装配。
 * 仅在类路径存在 OpenFeign 且配置了 flowable-jet.client.app-key 时才注册拦截器，
 * 修复上游「无条件注册导致无 OpenFeign 时启动失败 / 空凭证用随机 UUID 兜底」的已知限制。
 */
@AutoConfiguration
@ConditionalOnClass(RequestInterceptor.class)
@ConditionalOnProperty(prefix = "flowable-jet.client", name = "app-key")
@EnableConfigurationProperties(FlowJetClientProperties.class)
public class JetSignAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    public JetSignInterceptor jetSignInterceptor(FlowJetClientProperties properties) {
        return new JetSignInterceptor(properties.getAppKey(), properties.getAppSecret());
    }
}
