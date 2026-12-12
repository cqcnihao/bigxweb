package com.cqcnihao.bigx.gateway.filter;

import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.UUID;

/**
 * 网关链路追踪过滤器（WebFlux / Reactor）。
 * <p>
 * 作为整条链路的起点：优先复用上游传入的 {@code X-Trace-Id}，缺失时生成一个，
 * 然后回写到请求头透传给下游服务，使网关与所有下游服务的日志能按同一个 traceId 串联。
 * <p>
 * 与 servlet 侧的 {@code TraceIdInterceptor} 对应，但 WebFlux 是响应式跨线程执行的，
 * 无法只靠线程绑定的 MDC，因此在订阅时写入 MDC、在每个信号（onNext/onError/onComplete）
 * 时重新绑定，链路结束（doFinally）后清理，避免线程复用时串号。
 * <p>
 * 只写 traceId 到 MDC；businessType/env 由 logback pattern 的 {@code %X{key:-default}}
 * 从 springProperty 回退，无需在此重复设置。
 */
@Slf4j
@Component
public class TraceIdGlobalFilter implements GlobalFilter, Ordered {

    /** 与下游 big-web-common / Nacos 约定一致的链路追踪头 */
    public static final String TRACE_HEADER = "X-Trace-Id";

    /** 供路由级 filter（如 SignRequest）复用同一 traceId 的 exchange 属性 key */
    public static final String TRACE_ID_ATTR = TraceIdGlobalFilter.class.getName() + ".traceId";

    private static final String GATEWAY_NAME = "big-gateway";
    private static final String MDC_TRACE_ID = "traceId";

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String traceId = exchange.getRequest().getHeaders().getFirst(TRACE_HEADER);
        if (traceId == null || traceId.isBlank()) {
            traceId = GATEWAY_NAME + "-" + UUID.randomUUID();
        }
        final String finalTraceId = traceId;
        exchange.getAttributes().put(TRACE_ID_ATTR, finalTraceId);

        // 透传给下游：下游 GatewayValidationFilter 与各服务的 TraceIdInterceptor 会复用此值
        ServerHttpRequest mutated = exchange.getRequest().mutate()
                .headers(headers -> headers.set(TRACE_HEADER, finalTraceId))
                .build();
        ServerWebExchange mutatedExchange = exchange.mutate().request(mutated).build();

        final long start = System.currentTimeMillis();
        final String method = exchange.getRequest().getMethod().name();
        final String path = exchange.getRequest().getURI().getPath();

        return Mono.defer(() -> {
                    MDC.put(MDC_TRACE_ID, finalTraceId);
                    log.info(">>> 请求开始: {} {}", method, path);
                    return chain.filter(mutatedExchange);
                })
                // 订阅链上的每个信号都可能落在不同线程，逐个重新绑定 MDC
                .doOnEach(signal -> MDC.put(MDC_TRACE_ID, finalTraceId))
                .doFinally(signalType -> {
                    log.info("<<< 请求完成: {} {} | 耗时: {}ms", method, path,
                            System.currentTimeMillis() - start);
                    MDC.remove(MDC_TRACE_ID);
                });
    }

    @Override
    public int getOrder() {
        // 必须早于鉴权（-100），保证鉴权失败/拒绝的响应日志也带 traceId
        return -200;
    }
}
