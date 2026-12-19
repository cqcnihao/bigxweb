package com.cqcnihao.bigx.flowjet.server.controller;

import com.cqcnihao.bigx.flowjet.server.service.JetProcessService;
import com.cqcnihao.bigx.flowjet.server.support.JetResponse;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/** 流程发起 / 我的流程 / 详情 / 撤回。 */
@RestController
@RequestMapping("/flow-jet/processes")
@ConditionalOnMissingBean(JetProcessController.class)
public class JetProcessController {

    private final JetProcessService service;

    public JetProcessController(JetProcessService service) { this.service = service; }

    @PostMapping("/start")
    public JetResponse<Object> start(@RequestBody Map<String, Object> body) {
        @SuppressWarnings("unchecked")
        Map<String, Object> variables = body.get("variables") instanceof Map<?, ?> map
                ? (Map<String, Object>) map : Map.of();
        return JetResponse.ok(service.start(str(body, "businessType"),
                str(body, "businessKey"), variables));
    }

    @GetMapping("/mine")
    public JetResponse<Object> mine() {
        return JetResponse.ok(service.myInstances());
    }

    @GetMapping("/{processInstanceId}")
    public JetResponse<Object> detail(@PathVariable String processInstanceId) {
        return JetResponse.ok(service.detail(processInstanceId));
    }

    @PostMapping("/{processInstanceId}/withdraw")
    public JetResponse<Object> withdraw(@PathVariable String processInstanceId) {
        return JetResponse.ok(service.withdraw(processInstanceId));
    }

    private static String str(Map<String, Object> body, String key) {
        Object value = body.get(key);
        return value == null ? null : String.valueOf(value);
    }
}
