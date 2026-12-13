package com.cqcnihao.bigx.web.common.advice;

import com.cqcnihao.bigx.common.IResult;
import com.cqcnihao.bigx.common.Result;
import org.springframework.core.MethodParameter;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.http.converter.AbstractJacksonHttpMessageConverter;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.converter.json.AbstractJackson2HttpMessageConverter;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyAdvice;

/**
 * 全局响应体增强器：自动将 Controller 返回值包装为 Result.success(data)
 * <p>
 * 排除以下情况：
 * - 返回类型已是 {@link IResult} 实现（Result、ApiResponse 等，避免重复包装）
 * - 方法标注 @IgnoreResultWrapper（可选注解）
 * - 非 JSON 转换器（ByteArrayHttpMessageConverter / ResourceHttpMessageConverter 等，
 *   文件下载、SSE 等二进制/流式响应）——包装成 Result 后与已按声明类型选定的转换器不匹配，
 *   会触发 ClassCastException（如 byte[] 端点拿到 Result）
 * <p>
 * 注意：本 Advice 必须<b>先于</b> big-Encrypt 的 SmEncryptResponseBodyAdvice 执行
 * （先包装成 Result，再由加密 Advice 加密 data 部分），否则会先加密再被包装一层，前端解不出来。
 * <p>
 * 顺序值需恒小于 {@code com.cqcnihao.bigx.encrypt.EncryptOrders.ENCRYPT_RESPONSE}
 * （当前为 {@code Ordered.LOWEST_PRECEDENCE - 100}）；若调整此处，务必同步核对 big-Encrypt。
 */
@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE + 100)
public class ResultResponseAdvice implements ResponseBodyAdvice<Object> {

    /**
     * 不参与全局包装的第三方 REST 包前缀。
     * <p>
     * db-scheduler-ui 自带前端按<b>原始结构</b>解析其 API（如 tasks/all 期望裸
     * {@code {numberOfItems, items}}），若被包装成 {@code Result{code,data}} 会导致前端
     * 读不到 {@code items} 而抛异常、整页空白。其它服务无此包，判断对其零影响。
     */
    private static final String[] EXCLUDE_PACKAGE_PREFIXES = {"no.bekk.dbscheduler"};

    @Override
    public boolean supports(MethodParameter returnType, Class<? extends HttpMessageConverter<?>> converterType) {
        // 非 JSON 转换器（二进制/流式响应）直接放行，与 SmEncryptResponseBodyAdvice 的豁免策略对齐
        boolean isJackson = AbstractJackson2HttpMessageConverter.class.isAssignableFrom(converterType)
                || AbstractJacksonHttpMessageConverter.class.isAssignableFrom(converterType);
        if (!isJackson) {
            return false;
        }
        Class<?> type = returnType.getParameterType();
        // 二进制 body（经 ResponseEntity<byte[]> / Resource 返回）同样放行
        if (byte[].class == type || Resource.class.isAssignableFrom(type)) {
            return false;
        }
        // 第三方 UI 组件的 REST 契约保持原样，禁止包装
        Class<?> declaringClass = returnType.getContainingClass();
        if (declaringClass != null) {
            String packageName = declaringClass.getPackageName();
            for (String prefix : EXCLUDE_PACKAGE_PREFIXES) {
                if (packageName.startsWith(prefix)) {
                    return false;
                }
            }
        }
        return !IResult.class.isAssignableFrom(type);
    }

    @Override
    public Object beforeBodyWrite(Object body, MethodParameter returnType,
                                  MediaType selectedContentType,
                                  Class<? extends HttpMessageConverter<?>> selectedConverterType,
                                  ServerHttpRequest request, ServerHttpResponse response) {
        if (body == null) {
            return Result.success();
        }
        // 防御：非 JSON 转换器场景下 body 不应包装（supports 已放行，此处兜底）
        if (body instanceof byte[] || body instanceof Resource) {
            return body;
        }
        return Result.success(body);
    }
}