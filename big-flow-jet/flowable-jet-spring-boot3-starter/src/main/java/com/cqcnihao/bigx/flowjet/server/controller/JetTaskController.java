package com.cqcnihao.bigx.flowjet.server.controller;

import com.cqcnihao.bigx.flowjet.server.service.JetApprovalService;
import com.cqcnihao.bigx.flowjet.server.support.JetResponse;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/** 审批动作 REST 接口。 */
@RestController
@RequestMapping("/flow-jet/tasks")
@ConditionalOnMissingBean(JetTaskController.class)
public class JetTaskController {

    private final JetApprovalService service;

    public JetTaskController(JetApprovalService service) { this.service = service; }

    @PostMapping("/{taskId}/approve")
    public JetResponse<Object> approve(@PathVariable String taskId, @RequestBody(required = false) Map<String, Object> body) {
        return JetResponse.ok(service.approve(taskId, variables(body), comment(body)));
    }

    @PostMapping("/{taskId}/reject")
    public JetResponse<Object> reject(@PathVariable String taskId, @RequestBody(required = false) Map<String, Object> body) {
        return JetResponse.ok(service.reject(taskId, comment(body)));
    }

    @PostMapping("/{taskId}/transfer")
    public JetResponse<Object> transfer(@PathVariable String taskId, @RequestBody Map<String, Object> body) {
        return JetResponse.ok(service.transfer(taskId, str(body, "targetUserId"), comment(body)));
    }

    @PostMapping("/{taskId}/pre-approver")
    public JetResponse<Object> addPreApprover(@PathVariable String taskId, @RequestBody Map<String, Object> body) {
        return JetResponse.ok(service.addPreApprover(taskId, str(body, "userId"), comment(body)));
    }

    @PostMapping("/{taskId}/resolve-pre-sign")
    public JetResponse<Object> resolvePreSign(@PathVariable String taskId, @RequestBody(required = false) Map<String, Object> body) {
        return JetResponse.ok(service.resolvePreSign(taskId, comment(body)));
    }

    @PostMapping("/rollback")
    public JetResponse<Object> rollback(@RequestBody Map<String, Object> body) {
        return JetResponse.ok(service.rollbackToNode(str(body, "processInstanceId"),
                str(body, "targetActivityId"), comment(body)));
    }

    /** 缺失字段返回 null，避免 String.valueOf(null) 变成字符串 "null" 绕过非空校验。 */
    private static String str(Map<String, Object> body, String key) {
        if (body == null) {
            return null;
        }
        Object value = body.get(key);
        return value == null ? null : String.valueOf(value);
    }

    private static String comment(Map<String, Object> body) {
        return body == null || body.get("comment") == null ? "" : String.valueOf(body.get("comment"));
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> variables(Map<String, Object> body) {
        if (body == null || !(body.get("variables") instanceof Map<?, ?> map)) {
            return Map.of();
        }
        return (Map<String, Object>) map;
    }
}
