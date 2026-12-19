package com.cqcnihao.bigx.flowjet.core.service;

import com.cqcnihao.bigx.flowjet.common.FlowUser;
import com.cqcnihao.bigx.flowjet.common.FlowUserContext;
import com.cqcnihao.bigx.flowjet.common.JetBizException;
import com.cqcnihao.bigx.flowjet.core.db.JetBizDao;
import org.flowable.engine.HistoryService;
import org.flowable.engine.RepositoryService;
import org.flowable.engine.RuntimeService;
import org.flowable.engine.history.HistoricProcessInstance;
import org.flowable.engine.repository.Deployment;
import org.flowable.engine.repository.ProcessDefinition;
import org.flowable.engine.runtime.ProcessInstance;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 模型 / 表单 / 部署 / 发起：对应 /flow_jet/def 的 13 个能力。 */
public class JetFlowModelService {

    private final RepositoryService repositoryService;
    private final RuntimeService runtimeService;
    private final HistoryService historyService;
    private final JetBizDao dao;

    public JetFlowModelService(RepositoryService repositoryService, RuntimeService runtimeService,
                               HistoryService historyService, JetBizDao dao) {
        this.repositoryService = repositoryService;
        this.runtimeService = runtimeService;
        this.historyService = historyService;
        this.dao = dao;
    }

    public Map<String, Object> create(String modelKey, String name, String category, Integer isForm, String groupCode) {
        if (modelKey == null || modelKey.isBlank()) {
            throw new JetBizException(-1, "模型 key 不能为空");
        }
        if (name == null || name.isBlank()) {
            // jet_process_model.name NOT NULL，缺省直接落库会变 500
            name = modelKey;
        }
        try {
            dao.createModel(modelKey, name, category, groupCode, modelKey, operator(), null);
        } catch (org.springframework.dao.DuplicateKeyException e) {
            // uk_model_key(model_key,version) 唯一键：重复创建落成 500 不如直接给业务错误
            throw new JetBizException(-1, "模型已存在: " + modelKey);
        }
        Map<String, Object> model = dao.selectModelByKey(modelKey);
        return Map.of("modelId", String.valueOf(model.get("id")), "key", modelKey,
                "name", name == null ? "" : name);
    }

    public Map<String, Object> createForm(String modelId, String formJson) {
        if (modelId == null || modelId.isBlank()) {
            throw new JetBizException(-1, "modelId 不能为空");
        }
        if (formJson == null || formJson.isBlank()) {
            throw new JetBizException(-1, "formJson 不能为空");
        }
        model(modelId);
        dao.saveForm(modelId, formJson, operator());
        return Map.of("modelId", modelId, "formJson", formJson);
    }

    @Transactional
    public Map<String, Object> deploy(String modelId, String bpmn, String svg) {
        Map<String, Object> model = model(modelId);
        String key = String.valueOf(model.get("model_key"));
        if (bpmn == null || !bpmn.contains("<definitions")) {
            throw new JetBizException(-1, "BPMN XML 无效");
        }
        Deployment deployment = repositoryService.createDeployment()
                .name(key + "-deploy").key(key)
                .addString(key + ".bpmn20.xml", bpmn)
                .addString(key + ".svg", svg == null ? "" : svg)
                .deploy();
        ProcessDefinition definition = repositoryService.createProcessDefinitionQuery()
                .deploymentId(deployment.getId()).singleResult();
        if (definition == null) {
            throw new JetBizException(-1, "BPMN 中未找到可部署的流程定义");
        }
        dao.saveModelDef(modelId, definition.getId(), definition.getKey(), definition.getName(), definition.getVersion());
        dao.tempSave(modelId, bpmn, svg);
        dao.markDraftByModelKeyExcept(key, modelId);
        dao.markDeployed(modelId);
        return Map.of("deploymentId", deployment.getId(), "processDefinitionId", definition.getId(),
                "key", definition.getKey(), "version", definition.getVersion());
    }

    @Transactional
    public Map<String, Object> tempSave(String modelId, String bpmn, String svg) {
        dao.tempSave(modelId, bpmn, svg);
        return Map.of("modelId", modelId, "saved", true);
    }

    public Map<String, Object> getFlow(String modelId) {
        Map<String, Object> result = new LinkedHashMap<>(model(modelId));
        result.put("form", dao.getForm(modelId));
        return result;
    }

    public Map<String, Object> getForm(String modelId) {
        return dao.getForm(modelId);
    }

    public List<Map<String, Object>> oaList() {
        return dao.listDeployedModels();
    }

    public List<Map<String, Object>> defList(String key) {
        return dao.listDefs(key);
    }

    public Map<String, Object> page(String category, int pageNum, int pageSize) {
        return Map.of("records", dao.listModels(category, pageNum, pageSize), "total", dao.countModels(category),
                "pageNum", pageNum, "pageSize", pageSize);
    }

    @Transactional
    public Map<String, Object> start(String modelId, Map<String, Object> variables) {
        Map<String, Object> model = model(modelId);
        ProcessDefinition definition = repositoryService.createProcessDefinitionQuery()
                .processDefinitionKey(String.valueOf(model.get("model_key"))).latestVersion().singleResult();
        if (definition == null) {
            throw new JetBizException(-1, "模型未部署: " + modelId);
        }
        Map<String, Object> vars = new HashMap<>(variables == null ? Map.of() : variables);
        Object cc = vars.remove("ccUserIds");
        Object rawBusinessKey = vars.remove("businessKey");
        String businessKey = rawBusinessKey == null ? null : String.valueOf(rawBusinessKey).trim();
        if (businessKey != null && businessKey.isBlank()) {
            businessKey = null;
        }
        vars.put("initiator", operator());
        ProcessInstance instance = runtimeService.startProcessInstanceById(definition.getId(), businessKey, vars);
        addCcUsers(instance.getId(), operator(), cc);
        return Map.of("processInstanceId", instance.getId(),
                "businessKey", instance.getBusinessKey() == null ? "" : instance.getBusinessKey());
    }

    @Transactional
    public Map<String, Object> startBizFlow(String bizType, String bizId, String businessKey,
                                            String title, String formData, Map<String, Object> variables) {
        if (bizType == null || bizType.isBlank() || bizId == null || bizId.isBlank()) {
            // jet_process_business.biz_id / jet_business_binding.business_type 均 NOT NULL，空值落库会变 500
            throw new JetBizException(-1, "bizType 与 bizId 不能为空");
        }
        String applyUserId = operator();
        validateBusinessInsertFields(bizId, bizType, businessKey, title, applyUserId);
        Map<String, Object> config = dao.getConfig(bizType);
        if (config == null) {
            throw new JetBizException(-1, "业务类型未绑定流程: " + bizType);
        }
        Map<String, Object> vars = new HashMap<>(variables == null ? Map.of() : variables);
        Object cc = vars.remove("ccUserIds");
        vars.put("initiator", applyUserId);
        vars.put("bizType", bizType);
        vars.put("bizId", bizId);
        String processKey = String.valueOf(config.get("process_key"));
        Object pinnedVersion = config.get("process_version");
        ProcessInstance instance;
        if (pinnedVersion != null && !String.valueOf(pinnedVersion).isBlank()) {
            // 绑定配置了具体版本时按版本启动，原实现忽略 process_version 总是起最新版
            int version;
            try {
                version = Integer.parseInt(String.valueOf(pinnedVersion).trim());
            } catch (NumberFormatException e) {
                throw new JetBizException(-1, "业务类型绑定的流程版本非法: " + pinnedVersion);
            }
            ProcessDefinition definition = repositoryService.createProcessDefinitionQuery()
                    .processDefinitionKey(processKey).processDefinitionVersion(version).singleResult();
            if (definition == null) {
                throw new JetBizException(-1, "流程绑定版本不存在: " + processKey + " v" + version);
            }
            instance = runtimeService.startProcessInstanceById(definition.getId(), businessKey, vars);
        } else {
            instance = runtimeService.startProcessInstanceByKey(processKey, businessKey, vars);
        }
        dao.insertBusiness(bizId, bizType, businessKey, instance.getId(), title, applyUserId, formData);
        addCcUsers(instance.getId(), applyUserId, cc);
        return Map.of("processInstanceId", instance.getId(), "bizId", bizId,
                "businessKey", businessKey == null ? "" : businessKey);
    }

    /** 重新提交：驳回/撤回会删除运行时实例，因此必须查历史实例拿流程定义 key 与 businessKey。 */
    @Transactional
    public Map<String, Object> resubmit(String processInstanceId, Map<String, Object> variables) {
        if (runtimeService.createProcessInstanceQuery().processInstanceId(processInstanceId).singleResult() != null) {
            throw new JetBizException(-1, "流程仍在运行，无需重新提交: " + processInstanceId);
        }
        HistoricProcessInstance old = historyService.createHistoricProcessInstanceQuery()
                .processInstanceId(processInstanceId).singleResult();
        String key = old == null || old.getProcessDefinitionKey() == null ? "" : old.getProcessDefinitionKey();
        if (key.isBlank()) {
            throw new JetBizException(-1, "流程实例不存在: " + processInstanceId);
        }
        Map<String, Object> business = dao.getBusinessByInstance(processInstanceId);
        String businessKey = old.getBusinessKey();
        if ((businessKey == null || businessKey.isBlank()) && business != null && business.get("business_key") != null) {
            businessKey = String.valueOf(business.get("business_key"));
        }
        // 重新提交必须沿用业务绑定的固定版本，不能因部署了新版本而静默改变流程定义
        String processKey = key;
        Object pinnedVersion = null;
        if (business != null && business.get("biz_type") != null) {
            Map<String, Object> config = dao.getConfig(String.valueOf(business.get("biz_type")));
            if (config != null) {
                if (config.get("process_key") != null && !String.valueOf(config.get("process_key")).isBlank()) {
                    processKey = String.valueOf(config.get("process_key"));
                }
                pinnedVersion = config.get("process_version");
            }
        }
        Map<String, Object> vars = new HashMap<>(variables == null ? Map.of() : variables);
        Object cc = vars.remove("ccUserIds");
        vars.put("initiator", operator());
        if (business != null) {
            // 新实例事件/详情仍要能按业务类型与业务单号回查
            if (business.get("biz_type") != null) {
                vars.putIfAbsent("bizType", String.valueOf(business.get("biz_type")));
            }
            if (business.get("biz_id") != null) {
                vars.putIfAbsent("bizId", String.valueOf(business.get("biz_id")));
            }
        }
        ProcessInstance instance;
        if (pinnedVersion != null && !String.valueOf(pinnedVersion).isBlank()) {
            int version;
            try {
                version = Integer.parseInt(String.valueOf(pinnedVersion).trim());
            } catch (NumberFormatException e) {
                throw new JetBizException(-1, "业务类型绑定的流程版本非法: " + pinnedVersion);
            }
            ProcessDefinition definition = repositoryService.createProcessDefinitionQuery()
                    .processDefinitionKey(processKey).processDefinitionVersion(version).singleResult();
            if (definition == null) {
                throw new JetBizException(-1, "流程绑定版本不存在: " + processKey + " v" + version);
            }
            instance = runtimeService.startProcessInstanceById(definition.getId(), businessKey, vars);
        } else {
            instance = runtimeService.startProcessInstanceByKey(processKey, businessKey, vars);
        }
        if (business != null && business.get("id") instanceof Number idNumber) {
            dao.updateBusinessProcessInstance(idNumber.longValue(), instance.getId());
        }
        addCcUsers(instance.getId(), operator(), cc);
        return Map.of("processInstanceId", instance.getId());
    }

    private Map<String, Object> model(String modelId) {
        Map<String, Object> model = dao.getModel(modelId);
        if (model == null) {
            throw new JetBizException(-1, "模型不存在: " + modelId);
        }
        return model;
    }

    private static void validateBusinessInsertFields(String bizId, String bizType, String businessKey,
                                                     String title, String applyUserId) {
        checkLength("bizId", bizId, 64);
        checkLength("bizType", bizType, 64);
        checkLength("businessKey", businessKey, 128);
        checkLength("title", title, 256);
        checkLength("applyUserId", applyUserId, 64);
    }

    private static void checkLength(String field, String value, int max) {
        if (value != null && value.length() > max) {
            throw new JetBizException(-1, field + " 长度不能超过 " + max + " 个字符");
        }
    }

    /** 发起时抄送：ccUserIds 支持 List / 逗号分隔字符串，DAO 层去重并排除发起人。 */
    private void addCcUsers(String processInstanceId, String from, Object cc) {
        if (cc == null) {
            return;
        }
        java.util.Collection<?> items;
        if (cc instanceof java.util.Collection<?> c) {
            items = c;
        } else {
            items = java.util.Arrays.asList(String.valueOf(cc).split("[,;，；]"));
        }
        for (Object item : items) {
            if (item != null && !String.valueOf(item).isBlank()) {
                dao.addCc(processInstanceId, from, String.valueOf(item).trim());
            }
        }
    }

    private String operator() {
        FlowUser user = FlowUserContext.get();
        return user == null || user.idAsString() == null ? "system" : user.idAsString();
    }
}
