package com.cqcnihao.bigx.flowjet.server.controller;

import com.cqcnihao.bigx.flowjet.server.service.JetModelService;
import com.cqcnihao.bigx.flowjet.server.support.JetResponse;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/** 模型 / 表单 / 分组 / 业务绑定 / 部署。 */
@RestController
@RequestMapping("/flow-jet/models")
@ConditionalOnMissingBean(JetModelController.class)
public class JetModelController {

    private final JetModelService service;

    public JetModelController(JetModelService service) { this.service = service; }

    @PostMapping
    public JetResponse<Object> save(@RequestBody Map<String, Object> body) {
        return JetResponse.ok(service.saveModel(
                str(body, "modelKey"), str(body, "name"), str(body, "groupCode"),
                str(body, "formKey"), str(body, "formJson"), str(body, "bpmnXml")));
    }

    @GetMapping
    public JetResponse<Object> list(@RequestParam(required = false) String groupCode) {
        return JetResponse.ok(service.models(groupCode));
    }

    @GetMapping("/{modelKey}")
    public JetResponse<Object> detail(@PathVariable String modelKey,
                                      @RequestParam(required = false) Integer version) {
        return JetResponse.ok(service.detail(modelKey, version));
    }

    @PostMapping("/{modelKey}/deploy")
    public JetResponse<Object> deploy(@PathVariable String modelKey,
                                      @RequestBody(required = false) Map<String, Object> body) {
        Integer version = null;
        if (body != null && body.get("version") != null && !String.valueOf(body.get("version")).isBlank()) {
            try {
                version = Integer.valueOf(String.valueOf(body.get("version")).trim());
            } catch (NumberFormatException e) {
                throw new com.cqcnihao.bigx.flowjet.server.support.JetException("400", "version 非法");
            }
        }
        return JetResponse.ok(service.deploy(modelKey, version));
    }

    @GetMapping("/forms")
    public JetResponse<Object> forms() {
        return JetResponse.ok(service.forms());
    }

    @PostMapping("/forms")
    public JetResponse<Object> saveForm(@RequestBody Map<String, Object> body) {
        return JetResponse.ok(service.saveForm(str(body, "formKey"), str(body, "name"), str(body, "formJson")));
    }

    @GetMapping("/forms/{formKey}")
    public JetResponse<Object> form(@PathVariable String formKey) {
        return JetResponse.ok(service.form(formKey));
    }

    @PostMapping("/groups")
    public JetResponse<Object> saveGroup(@RequestBody Map<String, Object> body) {
        int sort = 0;
        if (body.get("sort") != null && !String.valueOf(body.get("sort")).isBlank()) {
            try {
                sort = Integer.parseInt(String.valueOf(body.get("sort")).trim());
            } catch (NumberFormatException e) {
                throw new com.cqcnihao.bigx.flowjet.server.support.JetException("400", "sort 非法");
            }
        }
        return JetResponse.ok(service.saveGroup(str(body, "groupCode"), str(body, "name"),
                str(body, "parentCode"), sort));
    }

    @GetMapping("/groups")
    public JetResponse<Object> groups() {
        return JetResponse.ok(service.groups());
    }

    @PostMapping("/bindings")
    public JetResponse<Object> bind(@RequestBody Map<String, Object> body) {
        return JetResponse.ok(service.bindBusiness(str(body, "businessType"),
                str(body, "processKey"), str(body, "processVersion")));
    }

    private static String str(Map<String, Object> body, String key) {
        if (body == null) {
            return null;
        }
        Object value = body.get(key);
        return value == null ? null : String.valueOf(value);
    }
}
