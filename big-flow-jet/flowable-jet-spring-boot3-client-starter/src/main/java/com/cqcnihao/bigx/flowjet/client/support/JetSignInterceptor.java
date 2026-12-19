package com.cqcnihao.bigx.flowjet.client.support;

import com.cqcnihao.bigx.flowjet.common.JetSigner;
import feign.RequestInterceptor;
import feign.RequestTemplate;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

/**
 * 客户端 Feign 六段式签名拦截器（对齐上游 FlowJetSignInterceptor）：
 * 给每个 Feign 请求加 X-App-Id / X-Timestamp / X-Nonce / X-Sign 四个头。
 * <p>
 * 与上游的差异：本 Bean 由 {@code JetSignAutoConfiguration} 以 @ConditionalOnClass(OpenFeign)
 * + @ConditionalOnProperty(app-key) 条件注册，未配 app-key 或类路径无 OpenFeign 时都不注册，
 * 修正上游「无条件注册导致应用启动失败」的已知限制。
 */
public class JetSignInterceptor implements RequestInterceptor {

    private final String appKey;
    private final String appSecret;

    public JetSignInterceptor(String appKey, String appSecret) {
        this.appKey = appKey;
        this.appSecret = appSecret;
    }

    @Override
    public void apply(RequestTemplate template) {
        if (appKey == null || appKey.isBlank()) {
            return;
        }
        long timestamp = System.currentTimeMillis();
        String nonce = UUID.randomUUID().toString().replace("-", "");
        String body = bodyOf(template);
        String pathAndQuery = pathAndQuery(template.url());
        String sign = JetSigner.sign(appSecret, appKey, timestamp, nonce,
                template.method(), pathAndQuery, body);
        template.header(JetSigner.HEADER_APP_ID, appKey);
        template.header(JetSigner.HEADER_TIMESTAMP, String.valueOf(timestamp));
        template.header(JetSigner.HEADER_NONCE, nonce);
        template.header(JetSigner.HEADER_SIGN, sign);
    }

    private static String bodyOf(RequestTemplate template) {
        if (template.body() == null) {
            return "";
        }
        return new String(template.body(), StandardCharsets.UTF_8);
    }

    /** 服务端按应用内 path?query 验签；若 Feign 给出绝对 URL 则剥离 scheme/host/port。 */
    private static String pathAndQuery(String url) {
        if (url == null || url.isEmpty()) {
            return "";
        }
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            return url;
        }
        try {
            java.net.URI uri = java.net.URI.create(url);
            String path = uri.getRawPath() == null ? "" : uri.getRawPath();
            return uri.getRawQuery() == null ? path : path + "?" + uri.getRawQuery();
        } catch (Exception e) {
            return url;
        }
    }
}
