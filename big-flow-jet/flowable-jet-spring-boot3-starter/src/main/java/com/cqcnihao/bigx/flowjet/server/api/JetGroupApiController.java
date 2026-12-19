package com.cqcnihao.bigx.flowjet.server.api;

import com.cqcnihao.bigx.flowjet.common.JetRt;
import com.cqcnihao.bigx.flowjet.core.service.JetWorkGroupService;
import com.cqcnihao.bigx.flowjet.server.support.JetApi;
import com.cqcnihao.bigx.flowjet.server.support.JetApiGuard;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/** 上游 /flow_jet/group 的 6 个端点。 */
@RestController
@RequestMapping("/flow_jet/group")
@ConditionalOnMissingBean(JetGroupApiController.class)
public class JetGroupApiController {

    private final JetWorkGroupService service;
    private final JetApiGuard guard;

    public JetGroupApiController(JetWorkGroupService service, JetApiGuard guard) {
        this.service = service;
        this.guard = guard;
    }

    @PostMapping("/page")
    public JetRt<Object> page(@RequestBody(required = false) Map<String, Object> body) {
        Map<String, Object> b = body == null ? Map.of() : body;
        return JetRt.ok(service.page(JetApi.integer(b, "pageNum", 1), JetApi.integer(b, "pageSize", 20)));
    }

    @PostMapping("/list")
    public JetRt<Object> list(@RequestBody(required = false) Map<String, Object> body) {
        return JetRt.ok(service.list());
    }

    @PostMapping("/add")
    public JetRt<Object> add(@RequestBody Map<String, Object> body) {
        guard.requireAdmin();
        return JetRt.ok(service.add(JetApi.str(body, "keyWord"), JetApi.str(body, "name"), JetApi.str(body, "tenantId")));
    }

    @PostMapping("/add_group_user")
    public JetRt<Object> addGroupUser(@RequestBody Map<String, Object> body) {
        guard.requireAdmin();
        return JetRt.ok(service.addGroupUser(JetApi.str(body, "groupCode"), JetApi.str(body, "userId")));
    }

    @PostMapping("/page_work_group_user")
    public JetRt<Object> pageGroupUsers(@RequestBody Map<String, Object> body) {
        return JetRt.ok(service.pageGroupUsers(JetApi.str(body, "groupCode"),
                JetApi.integer(body, "pageNum", 1), JetApi.integer(body, "pageSize", 20)));
    }

    @PostMapping("/search_user")
    public JetRt<Object> search(@RequestBody Map<String, Object> body) {
        return JetRt.ok(service.searchUser(JetApi.str(body, "keyword", "")));
    }
}
