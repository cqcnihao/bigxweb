package com.cqcnihao.bigx.web.common.config;

import cn.dev33.satoken.interceptor.SaInterceptor;
import cn.dev33.satoken.router.SaRouter;
import cn.dev33.satoken.stp.StpUtil;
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
 */
@Configuration
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
public class SaTokenWebConfig implements WebMvcConfigurer {

    /** 免登录白名单：登录/注册/验证码/文档/健康探针/静态资源。
     *  actuator 仅放行 health（liveness/readiness 探针必需），env/heapdump 等
     *  敏感端点一律要求登录——防止直连服务端口探测（高风险#3 修复） */
    private static final String[] LOGIN_EXCLUDES = {
            "/auth/login", "/auth/captcha/**",
            "/error", "/actuator/health", "/actuator/health/**",
            "/doc.html", "/v3/api-docs/**", "/webjars/**", "/favicon.ico"
    };

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new SaInterceptor(handler ->
                SaRouter.match("/**")
                        .notMatch(LOGIN_EXCLUDES)
                        .check(r -> StpUtil.checkLogin())
        )).addPathPatterns("/**");
    }
}
