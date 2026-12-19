package com.cqcnihao.bigx.flowjet.server.support;

import com.cqcnihao.bigx.flowjet.common.JetSigner;
import com.cqcnihao.bigx.flowjet.core.spi.AppSecretProvider;
import com.cqcnihao.bigx.flowjet.server.JetProperties;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 服务间六段式签名校验（对齐上游 FlowJetSignFilter），开关 flowable-jet.sign-enabled。
 * <p>
 * 签名串：appId \n timestamp \n nonce \n METHOD \n path?query \n body
 * <ul>
 *   <li>请求头：X-App-Id / X-Timestamp / X-Nonce / X-Sign</li>
 *   <li>不带 X-App-Id 的请求直接放行（浏览器身份透传与服务间签名互不干扰）</li>
 *   <li>时间窗 ±sign-time-window 毫秒；nonce 在窗口内重复即拒绝（进程内缓存，多实例需换 Redis）</li>
 * </ul>
 * 与事件投递的 X-Jet-Sign（timestamp.body）互不干扰，各自独立。
 */
@Slf4j
public class JetSignFilter extends OncePerRequestFilter {

    public static final String SIGNED_ATTR = "JET_SIGNED";

    private final JetProperties properties;
    private final ObjectProvider<AppSecretProvider> secretProvider;
    private final ConcurrentHashMap<String, Long> nonceCache = new ConcurrentHashMap<>();

    public JetSignFilter(JetProperties properties, ObjectProvider<AppSecretProvider> secretProvider) {
        this.properties = properties;
        this.secretProvider = secretProvider;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        if (!properties.isSignEnabled()) {
            return true;
        }
        String path = pathWithinApplication(request);
        return !(path.startsWith("/flow-jet/") || path.startsWith("/flow_jet/"));
    }

    /** 去掉 context-path 后的应用内路径；带 server.servlet.context-path 时原始 URI 会多一段前缀。 */
    private static String pathWithinApplication(HttpServletRequest request) {
        String uri = request.getRequestURI();
        String ctx = request.getContextPath();
        if (ctx != null && !ctx.isEmpty() && uri.startsWith(ctx)) {
            return uri.substring(ctx.length());
        }
        return uri;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String appId = request.getHeader(JetSigner.HEADER_APP_ID);
        if (appId == null || appId.isBlank()) {
            chain.doFilter(request, response);
            return;
        }
        String secret = resolveSecret(appId);
        if (secret == null || secret.isBlank()) {
            reject(response, "未知接入方");
            return;
        }
        String timestamp = request.getHeader(JetSigner.HEADER_TIMESTAMP);
        String nonce = request.getHeader(JetSigner.HEADER_NONCE);
        String clientSign = request.getHeader(JetSigner.HEADER_SIGN);
        if (timestamp == null || nonce == null || clientSign == null
                || timestamp.isBlank() || nonce.isBlank() || clientSign.isBlank()) {
            reject(response, "签名头不完整");
            return;
        }
        long ts;
        try {
            ts = Long.parseLong(timestamp.trim());
        } catch (NumberFormatException e) {
            reject(response, "时间戳格式错误");
            return;
        }
        long now = System.currentTimeMillis();
        long window = properties.getSignTimeWindow();
        if (!withinWindow(ts, now, window)) {
            reject(response, "签名已过期");
            return;
        }
        JetCachedBodyRequestWrapper wrapper;
        try {
            wrapper = new JetCachedBodyRequestWrapper(request, 1024 * 1024);
        } catch (IOException e) {
            reject(response, HttpStatus.PAYLOAD_TOO_LARGE, "请求体过大");
            return;
        }
        // 签名串用应用内路径（去掉 context-path），与客户端 Feign 的相对 URL 一致
        String uri = pathWithinApplication(request);
        String pathAndQuery = uri
                + (request.getQueryString() == null || request.getQueryString().isEmpty()
                ? "" : "?" + request.getQueryString());
        String expected = JetSigner.sign(secret, appId, ts, nonce,
                request.getMethod(), pathAndQuery, wrapper.bodyUtf8());
        if (!MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8),
                clientSign.trim().getBytes(StandardCharsets.UTF_8))) {
            reject(response, "签名不匹配");
            return;
        }
        // 验签通过后再登记 nonce，避免未签名请求污染缓存；过期 nonce 允许续用并刷新时间戳
        Long prev = nonceCache.putIfAbsent(nonce, ts);
        if (prev != null) {
            if (withinWindow(prev, now, window)) {
                reject(response, "重复请求");
                return;
            }
            nonceCache.replace(nonce, prev, ts);
        }
        if (nonceCache.size() > properties.getSignNonceMaxSize()) {
            long expireBefore = now - window;
            nonceCache.values().removeIf(v -> v < expireBefore);
        }
        request.setAttribute(SIGNED_ATTR, Boolean.TRUE);
        chain.doFilter(wrapper, response);
    }

    /** 不直接用 Math.abs(now - ts)：ts 为 Long.MIN_VALUE 时相减会溢出成负数，绕过时间窗。 */
    private static boolean withinWindow(long ts, long now, long window) {
        if (window < 0) {
            return false;
        }
        try {
            long diff = Math.subtractExact(now, ts);
            return diff >= -window && diff <= window;
        } catch (ArithmeticException e) {
            return false;
        }
    }

    private String resolveSecret(String appId) {
        AppSecretProvider provider = secretProvider.getIfAvailable();
        if (provider != null) {
            String secret = provider.secret(appId);
            if (secret != null && !secret.isBlank()) {
                return secret;
            }
        }
        return properties.getSignApps() == null ? null : properties.getSignApps().get(appId);
    }

    private void reject(HttpServletResponse response, String msg) throws IOException {
        reject(response, HttpStatus.UNAUTHORIZED, msg);
    }

    private void reject(HttpServletResponse response, HttpStatus status, String msg) throws IOException {
        response.setStatus(status.value());
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write("{\"code\":" + status.value() + ",\"data\":null,\"msg\":\"" + msg + "\"}");
    }
}
