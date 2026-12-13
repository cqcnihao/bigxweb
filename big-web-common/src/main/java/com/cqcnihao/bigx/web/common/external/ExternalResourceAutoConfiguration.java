package com.cqcnihao.bigx.web.common.external;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * 外来资源白名单自动装配。
 * <p>
 * 只装配 {@link ExternalResourceRegistry}：规则由第①拦截器（{@code SaTokenWebConfig}）实时匹配生效。
 * 第②拦截器（big-common，order 10）不需要排除清单——外来资源一律要求登录，与它天然一致。
 * <p>
 * 注册表读取各服务<b>主数据源</b>中的 {@code sys_external_resource}，因此每个有主库的服务都要有这张表。
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@ConditionalOnProperty(prefix = "big.external-resource", name = "enabled", matchIfMissing = true)
@EnableConfigurationProperties(ExternalResourceProperties.class)
public class ExternalResourceAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    public ExternalResourceRegistry externalResourceRegistry(
            ExternalResourceProperties properties,
            ObjectProvider<JdbcTemplate> jdbcProvider,
            @Value("${spring.application.name:unknown}") String serviceName) {
        return new ExternalResourceRegistry(serviceName, properties, jdbcProvider);
    }
}
