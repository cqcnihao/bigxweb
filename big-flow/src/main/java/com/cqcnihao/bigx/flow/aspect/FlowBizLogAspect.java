package com.cqcnihao.bigx.flow.aspect;

import com.cqcnihao.bigx.flow.entity.FlowOperationLog;
import com.cqcnihao.bigx.flow.service.FlowOperationLogService;
import com.cqcnihao.bigx.web.common.annotation.OperationLog;
import cn.dev33.satoken.stp.StpUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.LocalDateTime;

/**
 * 业务级流程操作日志切面
 * <p>
 * 拦截 flow 包 Controller 上带 {@link OperationLog @OperationLog} 注解的<b>业务动作端点</b>
 * （发起实例、办理、驳回、转办、委派、加签、抄送、终止、挂起/恢复、催办、撤回、拾取等），
 * 补写业务级 {@code flow_operation_log} 表——供"流程操作历史"页面展示。
 * <p>
 * 与 big-web-common 的 OperationLogAspect（写通用 {@code operation_log} 表）互不干扰：
 * 同一注解两处落库，通用表记 API 审计，本表记业务动作历史。
 * <p>
 * 动作失败（异常抛出）也记录（status=fail + errorMsg），便于业务侧排查审批失败原因。
 *
 * @author bigweb
 */
@Slf4j
@Aspect
@Component
@RequiredArgsConstructor
public class FlowBizLogAspect {

    private final FlowOperationLogService flowOperationLogService;

    /** Spring Boot 4 容器无 Jackson 2 ObjectMapper bean，自建静态实例（线程安全） */
    private static final ObjectMapper PARAM_MAPPER = new ObjectMapper();

    private static final int MAX_TEXT_LENGTH = 2000;

    @Around("@annotation(operationLog) && within(com.cqcnihao.bigx.flow.controller..*)")
    public Object around(ProceedingJoinPoint joinPoint, OperationLog operationLog) throws Throwable {
        long start = System.currentTimeMillis();
        try {
            Object result = joinPoint.proceed();
            saveLog(operationLog, System.currentTimeMillis() - start, "success", null, joinPoint);
            return result;
        } catch (Throwable e) {
            saveLog(operationLog, System.currentTimeMillis() - start, "fail",
                    truncate(e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName()), joinPoint);
            throw e;
        }
    }

    private void saveLog(OperationLog operationLog, long duration, String status, String errorMsg, ProceedingJoinPoint joinPoint) {
        try {
            FlowOperationLog logEntry = new FlowOperationLog()
                    .setModule(operationLog.module())
                    .setType(operationLog.operationType())
                    .setDescription(operationLog.description())
                    .setStatus(status)
                    .setDuration(duration)
                    .setOperateTime(LocalDateTime.now());

            // 操作人（无登录上下文/系统内部调用时容错跳过）
            try {
                Object loginId = StpUtil.getLoginIdDefaultNull();
                if (loginId != null) {
                    logEntry.setOperatorId(String.valueOf(loginId));
                    Object userName = StpUtil.getSession().get("userName");
                    if (userName != null) {
                        logEntry.setOperatorName(String.valueOf(userName));
                    }
                }
            } catch (Exception ignored) {
                // no-op
            }

            // 请求上下文
            ServletRequestAttributes attrs = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
            if (attrs != null) {
                HttpServletRequest request = attrs.getRequest();
                logEntry.setRequestUri(request.getRequestURI());
                logEntry.setRequestMethod(request.getMethod());
                logEntry.setClientIp(resolveClientIp(request));
            }

            // 请求参数（JSON 序列化，截断存储）
            String params = serializeArgs(joinPoint);
            if (params != null) {
                logEntry.setRequestParams(params);
            }

            logEntry.setErrorMsg(errorMsg);
            flowOperationLogService.save(logEntry);
        } catch (Exception e) {
            // 日志落库失败不影响业务主流程
            log.warn("业务操作日志写入失败: module={}, type={}", operationLog.module(), operationLog.operationType(), e);
        }
    }

    private String serializeArgs(ProceedingJoinPoint joinPoint) {
        try {
            Object[] args = joinPoint.getArgs();
            if (args == null || args.length == 0) {
                return null;
            }
            StringBuilder sb = new StringBuilder("[");
            for (int i = 0; i < args.length; i++) {
                if (i > 0) {
                    sb.append(',');
                }
                Object arg = args[i];
                if (arg == null) {
                    sb.append("null");
                } else if (arg instanceof ServletRequestAttributes
                        || arg instanceof HttpServletRequest
                        || arg instanceof org.springframework.core.io.Resource
                        || arg instanceof byte[]) {
                    sb.append('"').append(arg.getClass().getSimpleName()).append('"');
                } else {
                    try {
                        sb.append(PARAM_MAPPER.writeValueAsString(arg));
                    } catch (Exception e) {
                        sb.append('"').append(arg).append('"');
                    }
                }
            }
            sb.append(']');
            return truncate(sb.toString());
        } catch (Exception e) {
            return null;
        }
    }

    private String truncate(String s) {
        if (s == null) {
            return null;
        }
        return s.length() > MAX_TEXT_LENGTH ? s.substring(0, MAX_TEXT_LENGTH) + "...(截断)" : s;
    }

    private String resolveClientIp(HttpServletRequest request) {
        String ip = request.getHeader("X-Forwarded-For");
        if (ip != null && !ip.isBlank() && !"unknown".equalsIgnoreCase(ip)) {
            int idx = ip.indexOf(',');
            return idx > 0 ? ip.substring(0, idx).trim() : ip.trim();
        }
        ip = request.getHeader("X-Real-IP");
        if (ip != null && !ip.isBlank() && !"unknown".equalsIgnoreCase(ip)) {
            return ip.trim();
        }
        return request.getRemoteAddr();
    }
}
