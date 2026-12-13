package com.cqcnihao.bigx.utils.interceptor;

import com.cqcnihao.bigx.utils.TraceIdGenerator;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.web.servlet.HandlerInterceptor;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * 链路追踪与日志上下文拦截器（对接 Hera 等集中式日志平台）。
 *
 * <p>为每个请求生成/透传 traceId，并把集中日志检索所需的结构化字段写入 MDC：
 * <ul>
 *   <li>{@code traceId}：链路标识，优先取 {@code X-Trace-Id} 请求头实现跨服务串联；</li>
 *   <li>{@code businessType}：服务名（spring.application.name），用于按服务维度检索；</li>
 *   <li>{@code env}：环境标识（spring.profiles.active），用于按环境维度检索；</li>
 *   <li>{@code userId}：当前登录用户 ID，取网关鉴权后注入的 {@code X-User-Id} 请求头，
 *       用于按用户维度检索（Hera 自定义字段 userId 也从此 MDC key 取值）。</li>
 * </ul>
 * 日志 pattern 用 {@code %X{traceId}} / {@code %X{businessType}} / {@code %X{env}} 输出这些字段。
 *
 * <p><b>注意 key 统一为小写 {@code traceId}</b>，与 logback pattern 保持一致；
 * 历史上曾写作大写 {@code TraceId} 导致日志字段为空。
 *
 * 使用方式：
 * 1. 在各模块的 WebConfig 中注册此拦截器
 * 2. 日志配置中添加 {@code %X{traceId}} 等占位符输出
 *
 * @author bigweb
 */
@Slf4j
public class TraceIdInterceptor implements HandlerInterceptor {

    public static final String TRACE_ID_KEY = "traceId";
    public static final String BUSINESS_TYPE_KEY = "businessType";
    public static final String ENV_KEY = "env";
    public static final String USER_ID_KEY = "userId";
    public static final String TRACE_ID_HEADER = "X-Trace-Id";
    public static final String USER_ID_HEADER = "X-User-Id";

    private String applicationName = "unknown";

    private String profile = "dev";

    public TraceIdInterceptor() {
    }

    /**
     * 由 {@code WebMvcConfig} 构造时传入 Spring 配置值。
     * 本拦截器不属于 Spring Bean（在各模块 WebMvcConfig 中 {@code new} 出来），
     * 因此不能用 {@code @Value} 注入，必须由调用方显式传入。
     */
    public TraceIdInterceptor(String applicationName, String profile) {
        if (applicationName != null && !applicationName.isEmpty()) {
            this.applicationName = applicationName;
        }
        if (profile != null && !profile.isEmpty()) {
            this.profile = profile;
        }
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        // 优先使用请求头中的 TraceId（支持跨服务传递）
        String traceId = request.getHeader(TRACE_ID_HEADER);
        if (traceId == null || traceId.isEmpty()) {
            traceId = TraceIdGenerator.generateTraceId();
        }

        // 写入 MDC 供日志 pattern 输出（Hera 采集后可按这些字段检索）
        MDC.put(TRACE_ID_KEY, traceId);
        MDC.put(BUSINESS_TYPE_KEY, applicationName);
        MDC.put(ENV_KEY, profile);
        // userId 取网关鉴权过滤器（SaTokenAuthGlobalFilter）注入的 X-User-Id；
        // 直连/白名单请求无此头时回退 unknown，保证 MDC key 始终有值。
        String userId = request.getHeader(USER_ID_HEADER);
        MDC.put(USER_ID_KEY, (userId == null || userId.isEmpty()) ? "unknown" : userId);

        // 放入响应头返回给客户端
        response.setHeader(TRACE_ID_HEADER, traceId);

        log.debug("请求开始: {} {}, traceId: {}",
                request.getMethod(), request.getRequestURI(), traceId);

        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
                                Object handler, Exception ex) {
        // 清理 MDC，防止内存泄漏与线程池复用导致的串号
        MDC.remove(TRACE_ID_KEY);
        MDC.remove(BUSINESS_TYPE_KEY);
        MDC.remove(ENV_KEY);
        MDC.remove(USER_ID_KEY);

        log.debug("请求完成: {} {}, Status: {}",
                request.getMethod(), request.getRequestURI(), response.getStatus());
    }
}
