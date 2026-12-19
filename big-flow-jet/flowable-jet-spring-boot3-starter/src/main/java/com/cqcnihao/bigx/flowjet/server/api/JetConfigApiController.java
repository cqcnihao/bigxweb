package com.cqcnihao.bigx.flowjet.server.api;

import com.cqcnihao.bigx.flowjet.common.JetRt;
import com.cqcnihao.bigx.flowjet.core.service.JetFlowConfigService;
import com.cqcnihao.bigx.flowjet.server.support.JetApi;
import com.cqcnihao.bigx.flowjet.server.support.JetApiGuard;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/** 上游 /flow_jet/config 的 4 个端点。 */
@RestController
@RequestMapping("/flow_jet/config")
@ConditionalOnMissingBean(JetConfigApiController.class)
public class JetConfigApiController {

    private final JetFlowConfigService service;
    private final JetApiGuard guard;

    public JetConfigApiController(JetFlowConfigService service, JetApiGuard guard) {
        this.service = service;
        this.guard = guard;
    }

    @PostMapping("/page")
    public JetRt<Object> page(@RequestBody(required = false) Map<String, Object> body) {
        Map<String, Object> b = body == null ? Map.of() : body;
        return JetRt.ok(service.page(JetApi.integer(b, "pageNum", 1), JetApi.integer(b, "pageSize", 20)));
    }

    @PostMapping("/get_version_list")
    public JetRt<Object> versionList(@RequestBody Map<String, Object> body) {
        return JetRt.ok(service.versionList(JetApi.str(body, "processDefinitionKey")));
    }

    @PostMapping("/flowConfig")
    public JetRt<Object> flowConfig(@RequestParam(required = false) String bizType,
                                    @RequestBody(required = false) Map<String, Object> body) {
        return JetRt.ok(service.flowConfig(JetApi.str(body == null ? Map.of() : body, "bizType", bizType)));
    }

    @PostMapping("/saveConfig")
    public JetRt<Object> saveConfig(@RequestBody Map<String, Object> body) {
        guard.requireAdmin();
        return JetRt.ok(service.saveConfig(JetApi.str(body, "bizType"), JetApi.str(body, "processDefinitionKey"),
                JetApi.str(body, "version"), JetApi.str(body, "name")));
    }
}
