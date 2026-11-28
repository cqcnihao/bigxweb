package com.cqcnihao.bigx.flow.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestTemplate;

import java.net.http.HttpClient;
import java.time.Duration;

/**
 * RestTemplate 统一配置（P1-6）
 * <p>
 * 通知渠道（企业微信/短信/钉钉）共用一个带超时配置的 RestTemplate Bean：
 * <ul>
 *   <li>连接超时 3 秒 / 读取超时 5 秒，避免外部 HTTP 服务变慢拖死业务线程</li>
 *   <li>底层使用 JDK HttpClient，自带连接复用（keep-alive 连接池）</li>
 * </ul>
 *
 * @author bigweb
 */
@Configuration
public class RestTemplateConfig {

    /** 连接超时（秒） */
    private static final int CONNECT_TIMEOUT_SECONDS = 3;

    /** 读取超时（秒） */
    private static final int READ_TIMEOUT_SECONDS = 5;

    /**
     * 通知渠道专用 RestTemplate（带连接/读取超时）
     */
    @Bean
    public RestTemplate notificationRestTemplate() {
        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(CONNECT_TIMEOUT_SECONDS))
                .build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(httpClient);
        factory.setReadTimeout(Duration.ofSeconds(READ_TIMEOUT_SECONDS));
        return new RestTemplate(factory);
    }
}
