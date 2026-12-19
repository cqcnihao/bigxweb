package com.cqcnihao.bigx.flowjet.server.api;

import com.cqcnihao.bigx.flowjet.common.JetRt;
import com.cqcnihao.bigx.flowjet.core.service.JetFlowTaskService;
import com.cqcnihao.bigx.flowjet.server.support.JetApi;
import com.cqcnihao.bigx.flowjet.server.support.JetApiGuard;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/** 上游 /flow_jet/task 的 19 个端点。 */
@RestController
@RequestMapping("/flow_jet/task")
@ConditionalOnMissingBean(JetTaskApiController.class)
public class JetTaskApiController {

    private final JetFlowTaskService service;
    private final JetApiGuard guard;

    public JetTaskApiController(JetFlowTaskService service, JetApiGuard guard) {
        this.service = service;
        this.guard = guard;
    }

    @PostMapping("/todo_list")
    public JetRt<Object> todoList(@RequestBody(required = false) Map<String, Object> body) {
        Map<String, Object> b = body == null ? Map.of() : body;
        return JetRt.ok(service.todoList(JetApi.currentUser(b), JetApi.integer(b, "pageNum", 1),
                JetApi.integer(b, "pageSize", 20)));
    }

    @PostMapping("/finished_list")
    public JetRt<Object> finishedList(@RequestBody(required = false) Map<String, Object> body) {
        Map<String, Object> b = body == null ? Map.of() : body;
        return JetRt.ok(service.finishedList(JetApi.currentUser(b), JetApi.integer(b, "pageNum", 1),
                JetApi.integer(b, "pageSize", 20)));
    }

    @PostMapping("/start_by_me_list")
    public JetRt<Object> startByMeList(@RequestBody(required = false) Map<String, Object> body) {
        Map<String, Object> b = body == null ? Map.of() : body;
        return JetRt.ok(service.startByMeList(JetApi.currentUser(b), JetApi.integer(b, "pageNum", 1),
                JetApi.integer(b, "pageSize", 20)));
    }

    @PostMapping("/todo_count")
    public JetRt<Object> todoCount(@RequestBody(required = false) Map<String, Object> body) {
        Map<String, Object> b = body == null ? Map.of() : body;
        return JetRt.ok(service.todoCount(JetApi.currentUser(b)));
    }

    @PostMapping("/finished_count")
    public JetRt<Object> finishedCount(@RequestBody(required = false) Map<String, Object> body) {
        Map<String, Object> b = body == null ? Map.of() : body;
        return JetRt.ok(service.finishedCount(JetApi.currentUser(b)));
    }

    @PostMapping("/start_by_me_count")
    public JetRt<Object> startByMeCount(@RequestBody(required = false) Map<String, Object> body) {
        Map<String, Object> b = body == null ? Map.of() : body;
        return JetRt.ok(service.startByMeCount(JetApi.currentUser(b)));
    }

    @PostMapping("/claim")
    public JetRt<Object> claim(@RequestParam(required = false) String taskId,
                               @RequestBody(required = false) Map<String, Object> body) {
        Map<String, Object> b = body == null ? Map.of() : body;
        String id = JetApi.str(b, "taskId", taskId);
        String userId = JetApi.currentUser(b);
        guard.assertCanHandle(id, userId);
        return JetRt.ok(service.claim(id, userId));
    }

    @PostMapping("/transfer")
    public JetRt<Object> transfer(@RequestBody Map<String, Object> body) {
        String taskId = JetApi.str(body, "taskId");
        guard.assertCanHandle(taskId, JetApi.currentUser(body));
        return JetRt.ok(service.transfer(taskId, JetApi.str(body, "targetUserId")));
    }

    @PostMapping("/cancel")
    public JetRt<Object> cancel(@RequestBody Map<String, Object> body) {
        String piid = JetApi.str(body, "processInstanceId");
        guard.assertInitiator(piid, JetApi.currentUser(body));
        return JetRt.ok(service.cancel(piid, JetApi.str(body, "reason", "")));
    }

    @PostMapping("/delegate")
    public JetRt<Object> delegate(@RequestBody Map<String, Object> body) {
        String taskId = JetApi.str(body, "taskId");
        guard.assertCanHandle(taskId, JetApi.currentUser(body));
        return JetRt.ok(service.addSign(taskId, JetApi.str(body, "userId")));
    }

    @PostMapping("/urge")
    public JetRt<Object> urge(@RequestBody Map<String, Object> body) {
        String taskId = JetApi.str(body, "taskId");
        guard.assertInitiator(service.processInstanceIdOfTask(taskId), JetApi.currentUser(body));
        return JetRt.ok(service.urge(taskId, JetApi.str(body, "comment", "")));
    }

    @PostMapping("/cc_list")
    public JetRt<Object> ccList(@RequestBody(required = false) Map<String, Object> body) {
        Map<String, Object> b = body == null ? Map.of() : body;
        // 已认证身份优先，避免通过 body.userId 查看他人抄送；未认证演示场景仍兼容 body.userId
        String userId = JetApi.currentUser(b);
        return JetRt.ok(service.ccList(userId, JetApi.integer(b, "unreadOnly", 0),
                JetApi.integer(b, "pageNum", 1), JetApi.integer(b, "pageSize", 20)));
    }

    @PostMapping("/cc_count")
    public JetRt<Object> ccCount(@RequestBody(required = false) Map<String, Object> body) {
        Map<String, Object> b = body == null ? Map.of() : body;
        return JetRt.ok(service.ccCount(JetApi.currentUser(b), JetApi.integer(b, "unreadOnly", 0)));
    }

    @PostMapping("/cc_unread_count")
    public JetRt<Object> ccUnreadCount(@RequestBody(required = false) Map<String, Object> body) {
        Map<String, Object> b = body == null ? Map.of() : body;
        return JetRt.ok(service.ccUnreadCount(JetApi.currentUser(b)));
    }

    @PostMapping("/cc_read")
    public JetRt<Object> ccRead(@RequestParam(required = false) String ccId,
                                @RequestBody(required = false) Map<String, Object> body) {
        Map<String, Object> b = body == null ? Map.of() : body;
        String id = JetApi.str(b, "ccId", ccId);
        if (id == null || id.isBlank()) {
            throw new com.cqcnihao.bigx.flowjet.common.JetBizException(-1, "ccId 不能为空");
        }
        return JetRt.ok(service.ccRead(id.trim(), JetApi.currentUser(b)));
    }

    @PostMapping("/cc_add")
    public JetRt<Object> ccAdd(@RequestBody Map<String, Object> body) {
        String piid = JetApi.str(body, "processInstanceId");
        guard.assertVisible(piid, JetApi.currentUser(body));
        return JetRt.ok(service.ccAdd(piid, JetApi.str(body, "userId")));
    }

    @PostMapping("/reject_targets")
    public JetRt<Object> rejectTargets(@RequestParam(required = false) String taskId,
                                       @RequestBody(required = false) Map<String, Object> body) {
        Map<String, Object> b = body == null ? Map.of() : body;
        String id = JetApi.str(b, "taskId", taskId);
        guard.assertCanHandle(id, JetApi.currentUser(b));
        return JetRt.ok(service.rejectTargets(id));
    }

    @PostMapping("/return")
    public JetRt<Object> returnTask(@RequestBody Map<String, Object> body) {
        String piid = JetApi.str(body, "processInstanceId");
        guard.assertCanHandleProcess(piid, JetApi.currentUser(body));
        return JetRt.ok(service.returnTask(piid,
                JetApi.str(body, "targetActivityId"), JetApi.str(body, "comment", "")));
    }

    @PostMapping("/task_detail")
    public JetRt<Object> taskDetail(@RequestParam(required = false) String taskId,
                                    @RequestBody(required = false) Map<String, Object> body) {
        Map<String, Object> b = body == null ? Map.of() : body;
        String id = JetApi.str(b, "taskId", taskId);
        guard.assertVisible(service.processInstanceIdOfTask(id), JetApi.currentUser(b));
        return JetRt.ok(service.taskDetail(id));
    }

    @PostMapping("/approve_detail")
    public JetRt<Object> approveDetail(@RequestParam(required = false) String processInstanceId,
                                       @RequestBody(required = false) Map<String, Object> body) {
        Map<String, Object> b = body == null ? Map.of() : body;
        String piid = JetApi.str(b, "processInstanceId", processInstanceId);
        guard.assertVisible(piid, JetApi.currentUser(b));
        return JetRt.ok(service.approveDetail(piid));
    }

    @PostMapping("/biz_approve_detail")
    public JetRt<Object> bizApproveDetail(@RequestParam(required = false) String bizId,
                                          @RequestParam(required = false) String bizType,
                                          @RequestBody(required = false) Map<String, Object> body) {
        Map<String, Object> b = body == null ? Map.of() : body;
        return JetRt.ok(service.bizApproveDetail(JetApi.str(b, "bizId", bizId),
                JetApi.str(b, "bizType", bizType)));
    }

    @PostMapping("/trace")
    public JetRt<Object> trace(@RequestParam(required = false) String taskId,
                               @RequestBody(required = false) Map<String, Object> body) {
        Map<String, Object> b = body == null ? Map.of() : body;
        String id = JetApi.str(b, "taskId", taskId);
        guard.assertVisible(service.processInstanceIdOfTask(id), JetApi.currentUser(b));
        return JetRt.ok(service.trace(id));
    }

    @PostMapping("/complete")
    public JetRt<Object> complete(@RequestBody Map<String, Object> body) {
        String taskId = JetApi.str(body, "taskId");
        guard.assertCanHandle(taskId, JetApi.currentUser(body));
        return JetRt.ok(service.complete(taskId, JetApi.vars(body),
                JetApi.str(body, "comment", ""), Boolean.TRUE.equals(body.get("pass"))));
    }
}
