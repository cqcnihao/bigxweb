package com.cqcnihao.bigx.flowjet.server.support;

import com.cqcnihao.bigx.flowjet.server.JetProperties;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/** 从 X-User-* 请求头恢复身份；关闭开关时不写入上下文。 */
public class JetIdentityFilter extends OncePerRequestFilter {

    private final JetProperties properties;

    public JetIdentityFilter(JetProperties properties) {
        this.properties = properties;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (!properties.isIdentityHeaderEnabled()) {
            chain.doFilter(request, response);
            return;
        }
        String userId = request.getHeader("X-User-Id");
        // 服务间验签已通过且无用户头：放行，身份交给 Supplier / 上下文，不做租户头强制（对齐上游）
        boolean signedCall = Boolean.TRUE.equals(request.getAttribute("JET_SIGNED"));
        if (signedCall && (userId == null || userId.isBlank())) {
            JetIdentity.set(new JetIdentity("", "", "flow:signed", ""));
            try {
                chain.doFilter(request, response);
            } finally {
                JetIdentity.clear();
            }
            return;
        }
        JetIdentity identity = new JetIdentity(
                userId,
                request.getHeader("X-User-Name"),
                request.getHeader("X-User-Roles"),
                request.getHeader("X-User-Permissions"));
        JetIdentity.set(identity);
        try {
            String tenantId = request.getHeader(properties.getTenantIdHeader());
            // 多租户开启且身份头开启时：登录用户缺租户头直接 401（对齐上游 enable-tenant；签名调用除外）
            if (properties.isTenantEnabled() && !signedCall && (tenantId == null || tenantId.isBlank())) {
                response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                response.setContentType("application/json;charset=UTF-8");
                response.getWriter().write("{\"code\":401,\"data\":null,\"msg\":\"缺少租户请求头 "
                        + properties.getTenantIdHeader() + "\"}");
                return;
            }
            if (userId != null && !userId.isBlank()) {
                com.cqcnihao.bigx.flowjet.common.FlowUser user = com.cqcnihao.bigx.flowjet.common.FlowUser.builder()
                        .id(longValue(userId))
                        .userId(userId)
                        .username(identity.userName())
                        .realName(request.getHeader("X-Real-Name"))
                        .tenantId(tenantId)
                        .build();
                com.cqcnihao.bigx.flowjet.common.FlowUserContext.set(user);
            }
            chain.doFilter(request, response);
        } finally {
            JetIdentity.clear();
            com.cqcnihao.bigx.flowjet.common.FlowUserContext.clear();
        }
    }

    private static Long longValue(String value) {
        try {
            return Long.valueOf(value);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
