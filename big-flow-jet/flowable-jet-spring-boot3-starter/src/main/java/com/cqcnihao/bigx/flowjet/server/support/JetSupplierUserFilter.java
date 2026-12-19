package com.cqcnihao.bigx.flowjet.server.support;

import com.cqcnihao.bigx.flowjet.common.FlowUser;
import com.cqcnihao.bigx.flowjet.common.FlowUserContext;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.function.Supplier;

/**
 * 对齐上游「接入方注册 Supplier&lt;FlowUser&gt; Bean 提供当前用户」的契约。
 *
 * 在请求级把 Supplier 结果写入 FlowUserContext，使 core 的 operator() 与 REST 入口
 * 的 JetApi.currentUser() 都能取到接入方身份，且与上游「Supplier Bean 优先级最高」
 * 的规则一致（本过滤器 order=11，排在身份头过滤器 order=10 之后，覆盖请求头身份）。
 *
 * 未注册 Supplier Bean 时不改变任何行为，仍由请求头或 body fallback 提供身份。
 */
public class JetSupplierUserFilter extends OncePerRequestFilter {

    private final ObjectProvider<Supplier<FlowUser>> supplierProvider;

    public JetSupplierUserFilter(ObjectProvider<Supplier<FlowUser>> supplierProvider) {
        this.supplierProvider = supplierProvider;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Supplier<FlowUser> supplier = supplierProvider.getIfAvailable();
        if (supplier == null) {
            chain.doFilter(request, response);
            return;
        }
        FlowUser user = supplier.get();
        if (user == null) {
            chain.doFilter(request, response);
            return;
        }
        FlowUserContext.set(user);
        try {
            chain.doFilter(request, response);
        } finally {
            FlowUserContext.clear();
        }
    }
}
