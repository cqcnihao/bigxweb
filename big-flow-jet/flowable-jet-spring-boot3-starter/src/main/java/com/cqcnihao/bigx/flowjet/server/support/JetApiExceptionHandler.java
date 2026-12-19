package com.cqcnihao.bigx.flowjet.server.support;

import com.cqcnihao.bigx.flowjet.common.JetBizException;
import com.cqcnihao.bigx.flowjet.common.JetRt;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** 只作用于 /flow_jet/** 的 4 个 API，不污染宿主全局异常处理。 */
@RestControllerAdvice(assignableTypes = {
        com.cqcnihao.bigx.flowjet.server.api.JetDefApiController.class,
        com.cqcnihao.bigx.flowjet.server.api.JetTaskApiController.class,
        com.cqcnihao.bigx.flowjet.server.api.JetConfigApiController.class,
        com.cqcnihao.bigx.flowjet.server.api.JetGroupApiController.class
})
@ConditionalOnMissingBean(JetApiExceptionHandler.class)
public class JetApiExceptionHandler {

    @ExceptionHandler(JetBizException.class)
    public JetRt<Void> handle(JetBizException e) {
        return JetRt.fail(e.code(), e.getMessage());
    }

    @ExceptionHandler(JetException.class)
    public JetRt<Void> handle(JetException e) {
        int code;
        try {
            code = Integer.parseInt(e.code());
        } catch (Exception ignored) {
            code = -1;
        }
        return JetRt.fail(code, e.getMessage());
    }
}
