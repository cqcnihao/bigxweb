package com.cqcnihao.bigx.common;

import com.cqcnihao.bigx.core.exception.BusinessException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.MediaType;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import jakarta.validation.ConstraintViolationException;
import java.io.IOException;
import java.io.PrintWriter;
import java.sql.SQLException;
import java.util.stream.Collectors;

// Sa-Token 异常类（可选，仅在 Sa-Token 依赖存在时加载）
import cn.dev33.satoken.exception.NotLoginException;
import cn.dev33.satoken.exception.NotPermissionException;
import cn.dev33.satoken.exception.NotRoleException;

/**
 * 全局异常处理器
 * 统一处理所有模块的异常，返回标准化的 Result 响应
 * 仅在 Servlet 环境（Spring MVC）中生效
 * 
 * @author bigweb
 */
@Slf4j
@RestControllerAdvice
@Order(Ordered.LOWEST_PRECEDENCE) // 子类可通过 @Order(更小值) 获得更高优先级
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
public class GlobalExceptionHandler {

    /**
     * 业务异常
     * 用于处理自定义的业务逻辑错误
     */
    @ExceptionHandler(BusinessException.class)
    public Result<Void> handleBusinessException(BusinessException e) {
        log.warn("业务异常: code={}, msg={}", e.getCode(), e.getMessage());
        return Result.error(e.getCode(), e.getMessage());
    }

    /**
     * 参数校验异常（@RequestBody JSON）
     * 处理 @Valid/@Validated 注解的校验失败
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public Result<Void> handleMethodArgumentNotValidException(MethodArgumentNotValidException e) {
        String message = e.getBindingResult().getFieldErrors().stream()
                .map(FieldError::getDefaultMessage)
                .collect(Collectors.joining(", "));
        log.warn("参数校验失败: {}", message);
        return Result.error(ResultCode.BAD_REQUEST.getCode(), message);
    }

    /**
     * 参数校验异常（表单绑定）
     * 处理表单提交时的参数校验失败
     */
    @ExceptionHandler(BindException.class)
    public Result<Void> handleBindException(BindException e) {
        String message = e.getFieldErrors().stream()
                .map(FieldError::getDefaultMessage)
                .collect(Collectors.joining(", "));
        log.warn("参数绑定失败: {}", message);
        return Result.error(ResultCode.BAD_REQUEST.getCode(), message);
    }

    /**
     * 单个参数校验异常
     * 处理 @RequestParam/@PathVariable 等单个参数校验
     */
    @ExceptionHandler(ConstraintViolationException.class)
    public Result<Void> handleConstraintViolationException(ConstraintViolationException e) {
        String message = e.getConstraintViolations().stream()
                .map(violation -> violation.getMessage())
                .collect(Collectors.joining(", "));
        log.warn("参数约束校验失败: {}", message);
        return Result.error(ResultCode.BAD_REQUEST.getCode(), message);
    }

    /**
     * 缺少请求参数异常
     */
    @ExceptionHandler(MissingServletRequestParameterException.class)
    public Result<Void> handleMissingServletRequestParameterException(MissingServletRequestParameterException e) {
        String message = "缺少必要参数: " + e.getParameterName();
        log.warn(message);
        return Result.error(ResultCode.BAD_REQUEST.getCode(), message);
    }

    /**
     * 参数类型不匹配异常
     * 如 /month?year=abcd（int 参数收到非数字）——按 400 返回参数错误而非 500
     */
    @ExceptionHandler(org.springframework.web.method.annotation.MethodArgumentTypeMismatchException.class)
    public Result<Void> handleMethodArgumentTypeMismatchException(
            org.springframework.web.method.annotation.MethodArgumentTypeMismatchException e) {
        String message = "参数 " + e.getName() + " 类型错误: " + e.getValue();
        log.warn(message);
        return Result.error(ResultCode.BAD_REQUEST.getCode(), message);
    }

    /**
     * 请求方法不支持异常
     */
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public Result<Void> handleHttpRequestMethodNotSupportedException(HttpRequestMethodNotSupportedException e) {
        // getSupportedMethods() 是数组，需转可读字符串（否则打印成 [Ljava.lang.String;@xxx）
        String[] methods = e.getSupportedMethods();
        String supported = methods == null ? "未知" : String.join(", ", methods);
        String message = "不支持 " + e.getMethod() + " 请求，支持的请求方法: " + supported;
        log.warn(message);
        return Result.error(ResultCode.BAD_REQUEST.getCode(), message);
    }

    /**
     * SQL异常
     * 数据库操作异常的统一处理
     */
    @ExceptionHandler(SQLException.class)
    public Result<Void> handleSQLException(SQLException e) {
        log.error("数据库异常: SQLState={}, ErrorCode={}, Message={}", 
                e.getSQLState(), e.getErrorCode(), e.getMessage(), e);
        return Result.error(ResultCode.INTERNAL_SERVER_ERROR.getCode(), "数据库操作失败，请联系管理员");
    }

    /**
     * 运行时异常
     * 处理未预期的运行时错误
     *
     * <p>SSE 特殊处理：当响应 Content-Type 已被设为 {@code text/event-stream} 时，
     * 不能返回 JSON {@link Result} 对象——Spring 的 {@code MappingJackson2HttpMessageConverter}
     * 不匹配该 Content-Type，会抛 {@code HttpMessageNotWritableException}。
     * 改为直接往 OutputStream 写一条 SSE 格式的错误事件，保持流的语义一致。</p>
     */
    @ExceptionHandler(RuntimeException.class)
    public Object handleRuntimeException(RuntimeException e,
                                         HttpServletRequest request,
                                         HttpServletResponse response) {
        log.error("运行时异常: {}", e.getMessage(), e);
        if (isSseRequest(request)) {
            return writeSseError(response, ResultCode.INTERNAL_SERVER_ERROR.getCode(), "服务器内部错误");
        }
        return Result.error(ResultCode.INTERNAL_SERVER_ERROR.getCode(), "服务器内部错误");
    }

    /**
     * 其他异常
     * 兜底处理所有未捕获的异常
     */
    @ExceptionHandler(Exception.class)
    public Object handleException(Exception e,
                                  HttpServletRequest request,
                                  HttpServletResponse response) {
        log.error("系统异常: {} - {}", e.getClass().getName(), e.getMessage(), e);
        if (isSseRequest(request)) {
            return writeSseError(response, ResultCode.INTERNAL_SERVER_ERROR.getCode(), "系统繁忙，请稍后再试");
        }
        return Result.error(ResultCode.INTERNAL_SERVER_ERROR.getCode(), "系统繁忙，请稍后再试");
    }

    /**
     * 判断当前请求是否为 SSE（Server-Sent Events）流式输出场景。
     * 判定依据：响应的 Content-Type 已被 Controller/Filter 设为 text/event-stream。
     */
    private static boolean isSseRequest(HttpServletRequest request) {
        return MediaType.TEXT_EVENT_STREAM_VALUE.equals(request.getAttribute("org.springframework.web.servlet.HandlerMapping.producibleMediaTypes"))
                || MediaType.TEXT_EVENT_STREAM_VALUE.equals(
                        request.getHeader("Accept"))
                || Boolean.TRUE.equals(request.getAttribute("isSse"));
    }

    /**
     * 直接向响应写入一条 SSE 格式的错误事件。
     * 不走 Spring MessageConverter，绕过 Content-Type 不匹配问题。
     */
    private static org.springframework.http.ResponseEntity<Void> writeSseError(
            HttpServletResponse response, String code, String message) {
        try {
            response.setStatus(HttpServletResponse.SC_OK);
            response.setContentType(MediaType.TEXT_EVENT_STREAM_VALUE);
            response.setCharacterEncoding("UTF-8");
            PrintWriter writer = response.getWriter();
            writer.write("data: [模型调用失败] code=" + code + " msg=" + message + "\n\n");
            writer.flush();
        } catch (IOException ignored) {
        }
        return org.springframework.http.ResponseEntity.ok().build();
    }

    // ==================== Sa-Token 认证异常处理 ====================
    // 以下方法仅在 Sa-Token 依赖存在时生效

    /**
     * 未登录异常
     */
    @ExceptionHandler(NotLoginException.class)
    @ConditionalOnClass(name = "cn.dev33.satoken.exception.NotLoginException")
    public Result<Void> handleNotLoginException(NotLoginException e) {
        log.warn("未登录: {}", e.getMessage());
        return Result.error("401", "未登录，请先登录");
    }

    /**
     * 无权限异常
     */
    @ExceptionHandler(NotPermissionException.class)
    @ConditionalOnClass(name = "cn.dev33.satoken.exception.NotPermissionException")
    public Result<Void> handleNotPermissionException(NotPermissionException e) {
        log.warn("无权限: {}", e.getMessage());
        return Result.error("403", "无权限访问");
    }

    /**
     * 无角色异常
     */
    @ExceptionHandler(NotRoleException.class)
    @ConditionalOnClass(name = "cn.dev33.satoken.exception.NotRoleException")
    public Result<Void> handleNotRoleException(NotRoleException e) {
        log.warn("无角色: {}", e.getMessage());
        return Result.error("403", "无角色权限");
    }
}