package com.cqcnihao.bigx.flowjet.server.support;

import com.cqcnihao.bigx.flowjet.server.JetProperties;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Instant;

/** 服务间 HMAC 校验；仅保护 /flow-jet/**，与身份头/数据权限独立。 */
@Slf4j
public class JetHmacFilter extends OncePerRequestFilter {

    private final JetProperties properties;

    public JetHmacFilter(JetProperties properties) {
        this.properties = properties;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        if (!properties.isHmacEnabled()) {
            return true;
        }
        if (Boolean.TRUE.equals(request.getAttribute(JetSignFilter.SIGNED_ATTR))) {
            // 六段式签名已通过（JetSignFilter order=4 先执行），不再要求两段式 HMAC 头
            return true;
        }
        String uri = request.getRequestURI();
        String ctx = request.getContextPath();
        if (ctx != null && !ctx.isEmpty() && uri.startsWith(ctx)) {
            uri = uri.substring(ctx.length());
        }
        return !(uri.startsWith("/flow-jet/") || uri.startsWith("/flow_jet/"));
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String timestamp = request.getHeader(properties.getTimestampHeader());
        String signature = request.getHeader(properties.getSignatureHeader());
        long ts;
        try {
            ts = Long.parseLong(timestamp);
        } catch (Exception e) {
            response.sendError(HttpStatus.UNAUTHORIZED.value(), "invalid timestamp");
            return;
        }
        long now = Instant.now().toEpochMilli();
        long window = 5 * 60 * 1000L;
        long diff;
        try {
            diff = Math.subtractExact(now, ts);
        } catch (ArithmeticException e) {
            response.sendError(HttpStatus.UNAUTHORIZED.value(), "stale timestamp");
            return;
        }
        if (diff < -window || diff > window) {
            response.sendError(HttpStatus.UNAUTHORIZED.value(), "stale timestamp");
            return;
        }
        JetCachedBodyRequestWrapper wrapper;
        try {
            wrapper = new JetCachedBodyRequestWrapper(request, 1024 * 1024);
        } catch (IOException e) {
            response.sendError(HttpStatus.PAYLOAD_TOO_LARGE.value(), "request body too large");
            return;
        }
        if (!JetHmac.verify(properties.getHmacSecret(), timestamp, wrapper.bodyUtf8(), signature)) {
            response.sendError(HttpStatus.UNAUTHORIZED.value(), "invalid signature");
            return;
        }
        chain.doFilter(wrapper, response);
    }
}
