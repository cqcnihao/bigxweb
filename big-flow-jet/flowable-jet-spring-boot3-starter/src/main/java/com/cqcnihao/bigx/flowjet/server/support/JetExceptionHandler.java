package com.cqcnihao.bigx.flowjet.server.support;

import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** 仅作用于 flow-jet 控制器，避免污染宿主工程的全局异常处理。 */
@RestControllerAdvice(assignableTypes = {
        com.cqcnihao.bigx.flowjet.server.controller.JetModelController.class,
        com.cqcnihao.bigx.flowjet.server.controller.JetProcessController.class,
        com.cqcnihao.bigx.flowjet.server.controller.JetTaskController.class,
        com.cqcnihao.bigx.flowjet.server.controller.JetEventAdminController.class
})
@ConditionalOnMissingBean(JetExceptionHandler.class)
public class JetExceptionHandler {

    @ExceptionHandler(JetException.class)
    @ResponseStatus(HttpStatus.OK)
    public JetResponse<Void> handle(JetException e) {
        return JetResponse.fail(e.code(), e.getMessage());
    }
}
