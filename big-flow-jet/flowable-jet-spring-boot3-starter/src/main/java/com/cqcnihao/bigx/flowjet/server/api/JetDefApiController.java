package com.cqcnihao.bigx.flowjet.server.api;

import com.cqcnihao.bigx.flowjet.common.JetRt;
import com.cqcnihao.bigx.flowjet.core.service.JetFlowModelService;
import com.cqcnihao.bigx.flowjet.server.support.JetApi;
import com.cqcnihao.bigx.flowjet.server.support.JetApiGuard;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/** 上游 /flow_jet/def 的 13 个端点。 */
@RestController
@RequestMapping("/flow_jet/def")
@ConditionalOnMissingBean(JetDefApiController.class)
public class JetDefApiController {

    private final JetFlowModelService service;
    private final JetApiGuard guard;

    public JetDefApiController(JetFlowModelService service, JetApiGuard guard) {
        this.service = service;
        this.guard = guard;
    }

    @PostMapping("/create")
    public JetRt<Object> create(@RequestBody Map<String, Object> body) {
        guard.requireAdmin();
        return JetRt.ok(service.create(JetApi.str(body, "key"), JetApi.str(body, "name"),
                JetApi.str(body, "category"), JetApi.integer(body, "isForm", 0), JetApi.str(body, "groupCode")));
    }

    @PostMapping("/get_flow")
    public JetRt<Object> getFlow(@RequestParam(required = false) String modelId,
                                 @RequestBody(required = false) Map<String, Object> body) {
        return JetRt.ok(service.getFlow(JetApi.str(body == null ? Map.of() : body, "modelId", modelId)));
    }

    @PostMapping("/deploy")
    public JetRt<Object> deploy(@RequestBody Map<String, Object> body) {
        guard.requireAdmin();
        return JetRt.ok(service.deploy(JetApi.str(body, "modelId"), JetApi.str(body, "bpmn"), JetApi.str(body, "svg")));
    }

    @PostMapping("/temp_save")
    public JetRt<Object> tempSave(@RequestBody Map<String, Object> body) {
        guard.requireAdmin();
        return JetRt.ok(service.tempSave(JetApi.str(body, "modelId"), JetApi.str(body, "bpmn"), JetApi.str(body, "svg")));
    }

    @PostMapping("/create_form")
    public JetRt<Object> createForm(@RequestBody Map<String, Object> body) {
        guard.requireAdmin();
        return JetRt.ok(service.createForm(JetApi.str(body, "modelId"), JetApi.str(body, "formJson")));
    }

    @PostMapping("/oa_list")
    public JetRt<Object> oaList(@RequestBody(required = false) Map<String, Object> body) {
        return JetRt.ok(service.oaList());
    }

    @PostMapping("/def_list")
    public JetRt<Object> defList(@RequestBody Map<String, Object> body) {
        return JetRt.ok(service.defList(JetApi.str(body, "key")));
    }

    @PostMapping("/model_list")
    public JetRt<Object> modelList(@RequestBody Map<String, Object> body) {
        return JetRt.ok(service.page(JetApi.str(body, "category"),
                JetApi.integer(body, "pageNum", 1), JetApi.integer(body, "pageSize", 20)));
    }

    @PostMapping("/start")
    public JetRt<Object> start(@RequestBody Map<String, Object> body) {
        return JetRt.ok(service.start(JetApi.str(body, "modelId"), JetApi.vars(body)));
    }

    @PostMapping("/resubmit")
    public JetRt<Object> resubmit(@RequestBody Map<String, Object> body) {
        String piid = JetApi.str(body, "processInstanceId");
        guard.assertInitiator(piid, JetApi.currentUser(body));
        return JetRt.ok(service.resubmit(piid, JetApi.vars(body)));
    }

    @PostMapping("/biz_resubmit")
    public JetRt<Object> bizResubmit(@RequestBody Map<String, Object> body) {
        String piid = JetApi.str(body, "processInstanceId");
        guard.assertInitiator(piid, JetApi.currentUser(body));
        return JetRt.ok(service.resubmit(piid, JetApi.vars(body)));
    }

    @PostMapping("/start_biz_flow")
    public JetRt<Object> startBizFlow(@RequestBody Map<String, Object> body) {
        return JetRt.ok(service.startBizFlow(JetApi.str(body, "bizType"), JetApi.str(body, "bizId"),
                JetApi.str(body, "businessKey"), JetApi.str(body, "title"), JetApi.str(body, "formData"),
                JetApi.vars(body)));
    }

    @PostMapping("/page")
    public JetRt<Object> page(@RequestBody Map<String, Object> body) {
        return JetRt.ok(service.page(JetApi.str(body, "category"),
                JetApi.integer(body, "pageNum", 1), JetApi.integer(body, "pageSize", 20)));
    }
}
