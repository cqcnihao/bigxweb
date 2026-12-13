package com.cqcnihao.bigx.web.common.config;

import cn.dev33.satoken.context.SaHolder;
import cn.dev33.satoken.interceptor.SaInterceptor;
import cn.dev33.satoken.router.SaRouter;
import cn.dev33.satoken.stp.StpUtil;
import com.cqcnihao.bigx.web.common.external.ExternalResourceRegistry;
import com.cqcnihao.bigx.web.common.external.ExternalResourceRegistry.AuthMode;
import com.cqcnihao.bigx.web.common.external.ExternalResourceRegistry.Rule;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * sa-token 鉴权拦截器注册。
 * <p>
 * 关键缺失修复：项目内 Controller 早已标注 @SaCheckLogin/@SaCheckPermission，
 * 但从未注册 SaInterceptor，注解校验一直未生效（未登录也可访问业务接口）。
 * 本配置激活两件事：
 * <ol>
 *   <li>注解校验：@SaCheckLogin / @SaCheckPermission / @SaCheckRole 自动生效，
 *       权限数据经 SaTokenPermissionLoader（AuthScopeJdbc 直连 + 60s TTL 缓存）装配</li>
 *   <li>全局登录兜底：白名单外所有路由必须已登录（NotLoginException → 全局异常处理器 401）</li>
 * </ol>
 * 异常响应由 GlobalExceptionHandler 统一转换（401 未登录 / 403 无权限）。
 *
 * <p><b>SSE async dispatch 修复</b>：当 Controller 返回 {@code Flux<String>} 实现 SSE 时，
 * Tomcat 会在流结束（正常或异常）后做一次 {@code DispatcherType.ASYNC} 内部 dispatch
 * 来收尾。此时 Sa-Token 的 ThreadLocal 上下文尚未初始化，直接调用 {@code SaHolder.getStorage}
 * 会抛 {@code SaTokenContextException}。
 * <p>继承 SaInterceptor 覆盖 {@code preHandle}，在 ASYNC dispatch 时直接放行——
 * 初始请求已经通过注解 + 路由检查双重验证过登录，不需要重复检查。
 */
@Configuration
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
public class SaTokenWebConfig implements WebMvcConfigurer {

    /** 免登录白名单：登录/注册/验证码/文档/健康探针/静态资源。
     *  actuator 仅放行 health（liveness/readiness 探针必需），env/heapdump 等
     *  敏感端点一律要求登录——防止直连服务端口探测（高风险#3 修复）。
     *  注意：第三方资源（如 db-scheduler-ui）的路径不在此硬编码，统一由
     *  {@link ExternalResourceRegistry} 从 sys_external_resource 动态提供。 */
    private static final String[] LOGIN_EXCLUDES = {
            "/auth/login", "/auth/captcha/**",
            "/error", "/actuator/health", "/actuator/health/**",
            "/doc.html", "/v3/api-docs/**", "/webjars/**", "/favicon.ico"
    };

    private final ObjectProvider<ExternalResourceRegistry> externalResourceProvider;

    public SaTokenWebConfig(ObjectProvider<ExternalResourceRegistry> externalResourceProvider) {
        this.externalResourceProvider = externalResourceProvider;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        ExternalResourceRegistry externalResource = externalResourceProvider.getIfAvailable();

        registry.addInterceptor(new SaInterceptor(handler ->
                SaRouter.match("/**")
                        .notMatch(LOGIN_EXCLUDES)
                        .check(r -> {
                            // 外来资源一律要求登录；命中 PERM 规则时再校验权限
                            StpUtil.checkLogin();
                            if (externalResource != null) {
                                Rule rule = externalResource.match(SaHolder.getRequest().getRequestPath());
                                if (rule != null && rule.mode() == AuthMode.PERM) {
                                    StpUtil.checkPermission(rule.permission());
                                }
                            }
                        })
        ) {
            @Override
            public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
                if (request.getDispatcherType() == DispatcherType.ASYNC) {
                    return true;
                }
                return super.preHandle(request, response, handler);
            }
        }).addPathPatterns("/**");
    }
}