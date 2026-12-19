package com.cqcnihao.bigx.flowjet.server.service;

import com.cqcnihao.bigx.flowjet.core.db.JetBizDao;
import com.cqcnihao.bigx.flowjet.common.event.ProcessStatusEnum;
import com.cqcnihao.bigx.flowjet.server.JetProperties;
import com.cqcnihao.bigx.flowjet.server.event.ApprovalStatusEvent;
import com.cqcnihao.bigx.flowjet.server.event.JetOutboxStore;
import com.cqcnihao.bigx.flowjet.server.support.JetException;
import com.cqcnihao.bigx.flowjet.server.support.JetIdentity;
import org.flowable.engine.HistoryService;
import org.flowable.engine.RuntimeService;
import org.flowable.engine.TaskService;
import org.flowable.engine.history.HistoricProcessInstance;
import org.flowable.engine.repository.ProcessDefinition;
import org.flowable.engine.runtime.ProcessInstance;
import org.flowable.task.api.Task;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 流程发起、查询与撤销；数据权限限制"一条流程只对关系人可见"。由自动配置装配，不标 @Service 避免宿主扫描双注册。 */
public class JetProcessService {

    private final RuntimeService runtimeService;
    private final TaskService taskService;
    private final HistoryService historyService;
    private final JetBizDao dao;
    private final JetModelService modelService;
    private final JetOutboxStore outbox;
    private final JetProperties properties;

    public JetProcessService(RuntimeService runtimeService, TaskService taskService, HistoryService historyService,
                             JetBizDao dao, JetModelService modelService, JetOutboxStore outbox,
                             JetProperties properties) {
        this.runtimeService = runtimeService;
        this.taskService = taskService;
        this.historyService = historyService;
        this.dao = dao;
        this.modelService = modelService;
        this.outbox = outbox;
        this.properties = properties;
    }

    /** 发起流程：业务类型 → 绑定的流程定义版本；业务动作与 outbox 同事务（调用方开启事务即可）。 */
    @Transactional
    public Map<String, Object> start(String businessType, String businessKey, Map<String, Object> variables) {
        String normalizedBusinessKey = normalizeBusinessKey(businessKey);
        Map<String, Object> vars = new HashMap<>(variables == null ? Map.of() : variables);
        String initiator = operatorId();
        vars.put("initiator", initiator);
        vars.put("businessType", businessType);
        Object rawBizId = vars.get("bizId");
        String bizId = rawBizId == null || String.valueOf(rawBizId).isBlank()
                ? normalizedBusinessKey : String.valueOf(rawBizId);
        if (bizId != null && !bizId.isBlank()) {
            validateBusinessInsertFields(bizId, businessType, normalizedBusinessKey,
                    text(vars.get("title")), initiator);
            vars.putIfAbsent("bizId", bizId);
            vars.putIfAbsent("bizType", businessType);
        }
        ProcessDefinition definition = modelService.resolveDefinition(businessType);
        if (definition == null) {
            throw new JetException("404", "流程定义未部署: " + businessType);
        }
        ProcessInstance instance = runtimeService.startProcessInstanceById(definition.getId(), normalizedBusinessKey, vars);

        // 与 startBizFlow 对齐：core 的 ProcessStatusChangedEvent 从 jet_process_business 取 bizType/bizId，
        // 不写业务单时 Kafka/Feign 通道会退化成 bizType=default、bizId=""，消费端无法路由到 FlowBillService。
        if (bizId != null && !bizId.isBlank()) {
            dao.insertBusiness(bizId, businessType, normalizedBusinessKey, instance.getId(),
                    text(vars.get("title")), operatorId(), text(vars.get("formData")));
        }

        for (Task task : taskService.createTaskQuery().processInstanceId(instance.getId()).list()) {
            publish(ApprovalStatusEvent.TYPE_TASK_CREATED, instance, task, "START", "PENDING");
        }
        return Map.of("processInstanceId", instance.getId(),
                "processDefinitionKey", definition.getKey(),
                "businessKey", normalizedBusinessKey == null ? "" : normalizedBusinessKey,
                "definitionVersion", definition.getVersion());
    }

    /** 我可见的流程：发起人 + 我的待办 + 我的候选任务，去重。 */
    public List<Map<String, Object>> myInstances() {
        // 兼容接入方仅通过 Supplier<FlowUser> 提供身份（identity 头关闭）的场景
        String userId = currentUserId();
        if (userId == null || userId.isBlank()) {
            return List.of();
        }
        Map<String, ProcessInstance> found = new LinkedHashMap<>();
        runtimeService.createProcessInstanceQuery().variableValueEquals("initiator", userId).list()
                .forEach(p -> found.put(p.getId(), p));
        historyService.createHistoricProcessInstanceQuery().variableValueEquals("initiator", userId).list()
                .forEach(p -> found.putIfAbsent(p.getId(), null));
        taskService.createTaskQuery().taskAssignee(userId).list()
                .forEach(t -> found.putIfAbsent(t.getProcessInstanceId(), null));
        historyService.createHistoricTaskInstanceQuery().taskAssignee(userId).list()
                .forEach(t -> found.putIfAbsent(t.getProcessInstanceId(), null));
        for (Task task : taskService.createTaskQuery().taskCandidateUser(userId).list()) {
            found.putIfAbsent(task.getProcessInstanceId(), null);
        }
        List<String> groups = dao.listGroupCodesByUser(userId);
        if (!groups.isEmpty()) {
            for (Task task : taskService.createTaskQuery().taskCandidateGroupIn(groups).list()) {
                found.putIfAbsent(task.getProcessInstanceId(), null);
            }
        }
        List<Map<String, Object>> result = new ArrayList<>();
        found.forEach((id, instance) -> {
            // 通过待办/历史记录加入的实例在 map 里 value 为 null，需补查运行时/历史实例
            ProcessInstance running = instance != null ? instance
                    : runtimeService.createProcessInstanceQuery().processInstanceId(id).singleResult();
            HistoricProcessInstance historic = running == null
                    ? historyService.createHistoricProcessInstanceQuery().processInstanceId(id).singleResult() : null;
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("processInstanceId", id);
            row.put("businessKey", running != null && running.getBusinessKey() != null
                    ? running.getBusinessKey()
                    : (historic != null && historic.getBusinessKey() != null ? historic.getBusinessKey() : ""));
            row.put("ended", running == null);
            String definitionName = running != null ? running.getProcessDefinitionName()
                    : (historic == null ? null : historic.getProcessDefinitionName());
            String definitionKey = running != null ? running.getProcessDefinitionKey()
                    : (historic == null ? null : historic.getProcessDefinitionKey());
            row.put("processName", definitionName == null || definitionName.isBlank()
                    ? (definitionKey == null ? "" : definitionKey) : definitionName);
            row.put("processDefinitionKey", definitionKey == null ? "" : definitionKey);
            row.put("startTime", running != null && running.getStartTime() != null
                    ? String.valueOf(running.getStartTime())
                    : (historic != null && historic.getStartTime() != null ? String.valueOf(historic.getStartTime()) : ""));
            row.put("endTime", historic == null || historic.getEndTime() == null
                    ? "" : String.valueOf(historic.getEndTime()));
            result.add(row);
        });
        return result;
    }

    public Map<String, Object> detail(String processInstanceId) {
        assertVisible(processInstanceId);
        ProcessInstance instance = runtimeService.createProcessInstanceQuery()
                .processInstanceId(processInstanceId).singleResult();
        Map<String, Object> result = new LinkedHashMap<>();
        if (instance != null) {
            result.put("processInstanceId", instance.getId());
            result.put("processDefinitionId", instance.getProcessDefinitionId());
            result.put("businessKey", instance.getBusinessKey() == null ? "" : instance.getBusinessKey());
            result.put("processDefinitionKey", instance.getProcessDefinitionKey() == null ? "" : instance.getProcessDefinitionKey());
            result.put("processName", instance.getProcessDefinitionName() == null
                    ? (instance.getProcessDefinitionKey() == null ? "" : instance.getProcessDefinitionKey())
                    : instance.getProcessDefinitionName());
            result.put("ended", false);
            result.put("variables", runtimeService.getVariables(instance.getId()));
            result.put("tasks", taskService.createTaskQuery().processInstanceId(instance.getId()).list().stream()
                    .map(t -> Map.of("taskId", t.getId(), "name", t.getName() == null ? "" : t.getName(), "assignee",
                            t.getAssignee() == null ? "" : t.getAssignee())).toList());
            return result;
        }
        HistoricProcessInstance historic = historyService.createHistoricProcessInstanceQuery()
                .processInstanceId(processInstanceId).singleResult();
        if (historic == null) {
            throw new JetException("404", "流程实例不存在: " + processInstanceId);
        }
        Map<String, Object> vars = new LinkedHashMap<>();
        historyService.createHistoricVariableInstanceQuery().processInstanceId(processInstanceId).list()
                .forEach(v -> vars.put(v.getVariableName(), v.getValue()));
        result.put("processInstanceId", historic.getId());
        result.put("processDefinitionId", historic.getProcessDefinitionId());
        result.put("businessKey", historic.getBusinessKey() == null ? "" : historic.getBusinessKey());
        result.put("processDefinitionKey", historic.getProcessDefinitionKey() == null ? "" : historic.getProcessDefinitionKey());
        result.put("processName", historic.getProcessDefinitionName() == null
                ? (historic.getProcessDefinitionKey() == null ? "" : historic.getProcessDefinitionKey())
                : historic.getProcessDefinitionName());
        result.put("ended", true);
        result.put("startTime", historic.getStartTime() == null ? "" : String.valueOf(historic.getStartTime()));
        result.put("endTime", historic.getEndTime() == null ? "" : String.valueOf(historic.getEndTime()));
        result.put("variables", vars);
        result.put("tasks", historyService.createHistoricTaskInstanceQuery()
                .processInstanceId(processInstanceId).finished()
                .orderByHistoricTaskInstanceEndTime().desc().list().stream()
                .map(t -> Map.of("taskId", t.getId(), "name", t.getName() == null ? "" : t.getName(),
                        "assignee", t.getAssignee() == null ? "" : t.getAssignee(),
                        "endTime", t.getEndTime() == null ? "" : String.valueOf(t.getEndTime())))
                .toList());
        return result;
    }

    /** 发起人撤回：仅发起人可调用。 */
    @Transactional
    public Map<String, Object> withdraw(String processInstanceId) {
        ProcessInstance instance = runtimeService.createProcessInstanceQuery()
                .processInstanceId(processInstanceId).singleResult();
        if (instance == null) {
            throw new JetException("409", "流程已结束，不能撤回");
        }
        assertInitiator(processInstanceId);
        String type = ApprovalStatusEvent.TYPE_PROCESS_CANCELLED;
        // 先取变量再删实例：deleteProcessInstance 之后 runtimeService.getVariables 会抛实例不存在
        Map<String, Object> vars = runtimeService.getVariables(processInstanceId);
        runtimeService.deleteProcessInstance(processInstanceId, "WITHDRAW");
        dao.finishBusiness(processInstanceId, ProcessStatusEnum.CANCEL.code());
        String definitionKey = instance.getProcessDefinitionKey() == null ? ""
                : instance.getProcessDefinitionKey();
        outbox.publish(new ApprovalStatusEvent(
                java.util.UUID.randomUUID().toString(), type, processInstanceId,
                definitionKey, instance.getBusinessKey(), null, null, null, "WITHDRAW", "CANCELLED",
                operatorId(), operatorName(), vars, System.currentTimeMillis(),
                text(vars.get("bizType") == null ? vars.get("businessType") : vars.get("bizType"))), targetUrl());
        return Map.of("processInstanceId", processInstanceId, "status", "CANCELLED");
    }

    /** 供审批服务回写业务单终态。 */
    void finishBusiness(String processInstanceId, int businessStatus) {
        dao.finishBusiness(processInstanceId, businessStatus);
    }

    void assertVisible(String processInstanceId) {
        if (!properties.isDataScopeEnabled()) {
            return;
        }
        if (processInstanceId == null || processInstanceId.isBlank()) {
            throw new JetException("400", "processInstanceId 不能为空");
        }
        JetIdentity identity = JetIdentity.current();
        if (identity != null && (identity.hasRole("flow:admin") || identity.hasRole("flow:signed"))) {
            return;
        }
        String userId = currentUserId();
        if (userId == null || userId.isBlank()) {
            throw new JetException("401", "缺少身份信息，无法校验数据权限");
        }
        boolean related = !runtimeService.createProcessInstanceQuery()
                .processInstanceId(processInstanceId).variableValueEquals("initiator", userId).list().isEmpty()
                || !taskService.createTaskQuery().processInstanceId(processInstanceId).taskAssignee(userId).list().isEmpty()
                || !taskService.createTaskQuery().processInstanceId(processInstanceId).taskCandidateUser(userId).list().isEmpty();
        if (!related) {
            List<String> groups = dao.listGroupCodesByUser(userId);
            related = !groups.isEmpty() && !taskService.createTaskQuery().processInstanceId(processInstanceId)
                    .taskCandidateGroupIn(groups).list().isEmpty();
        }
        if (!related) {
            // 已结束流程在运行时表已删除，改从历史发起人/办理人/候选人/候选组与关系人留痕判断可见性
            related = !historyService.createHistoricProcessInstanceQuery().processInstanceId(processInstanceId)
                    .variableValueEquals("initiator", userId).list().isEmpty()
                    || !historyService.createHistoricTaskInstanceQuery().processInstanceId(processInstanceId)
                    .taskAssignee(userId).list().isEmpty()
                    || !historyService.createHistoricTaskInstanceQuery().processInstanceId(processInstanceId)
                    .taskCandidateUser(userId).list().isEmpty()
                    || !historyService.createHistoricTaskInstanceQuery().processInstanceId(processInstanceId)
                    .taskInvolvedUser(userId).list().isEmpty()
                    || dao.countTaskRelation(processInstanceId, userId) > 0;
        }
        if (!related) {
            List<String> groups = dao.listGroupCodesByUser(userId);
            related = !groups.isEmpty() && !historyService.createHistoricTaskInstanceQuery()
                    .processInstanceId(processInstanceId).taskInvolvedGroups(groups).list().isEmpty();
        }
        if (!related) {
            throw new JetException("403", "无权访问该流程");
        }
    }

    /** 审批动作权限：开启数据权限时仅办理人/候选人（及管理员）可处理，发起人仅可查看/催办/撤回。 */
    void assertCanHandle(Task task) {
        if (!properties.isDataScopeEnabled()) {
            return;
        }
        JetIdentity identity = JetIdentity.current();
        if (identity != null && (identity.hasRole("flow:admin") || identity.hasRole("flow:signed"))) {
            return;
        }
        String userId = currentUserId();
        if (userId == null || userId.isBlank()) {
            throw new JetException("401", "缺少身份信息，无法校验审批权限");
        }
        if (userId.equals(task.getAssignee())) {
            return;
        }
        if (!taskService.createTaskQuery().taskId(task.getId()).taskCandidateUser(userId).list().isEmpty()) {
            return;
        }
        List<String> groups = dao.listGroupCodesByUser(userId);
        if (!groups.isEmpty() && !taskService.createTaskQuery().taskId(task.getId())
                .taskCandidateGroupIn(groups).list().isEmpty()) {
            return;
        }
        throw new JetException("403", "仅当前任务办理人或候选人可处理该任务");
    }

    void assertInitiator(String processInstanceId) {
        if (!properties.isDataScopeEnabled()) {
            return;
        }
        JetIdentity identity = JetIdentity.current();
        if (identity != null && (identity.hasRole("flow:admin") || identity.hasRole("flow:signed"))) {
            return;
        }
        String userId = currentUserId();
        if (userId == null || userId.isBlank()) {
            throw new JetException("401", "缺少身份信息，无法校验发起人");
        }
        Object initiator = processVariable(processInstanceId, "initiator");
        if (!userId.equals(String.valueOf(initiator))) {
            throw new JetException("403", "仅发起人可撤回");
        }
    }

    private Object processVariable(String processInstanceId, String name) {
        if (runtimeService.createProcessInstanceQuery().processInstanceId(processInstanceId).singleResult() != null) {
            return runtimeService.getVariable(processInstanceId, name);
        }
        return historyService.createHistoricVariableInstanceQuery().processInstanceId(processInstanceId)
                .variableName(name).list().stream().findFirst()
                .map(v -> v.getValue()).orElse(null);
    }

    /** 当前用户 id：全项目统一由 JetIdentityResolver 解析，避免 core/starter 取到不同身份。 */
    private String currentUserId() {
        return com.cqcnihao.bigx.flowjet.server.support.JetIdentityResolver.currentUserId();
    }

    /** instance 可为 null（办结/驳回后流程实例已结束），此时从 task 与历史实例补齐上下文，避免 NPE。 */
    void publish(String type, ProcessInstance instance, Task task, String action, String status) {
        String piid = instance != null ? instance.getId()
                : (task != null ? task.getProcessInstanceId() : "");
        String definitionKey = instance != null ? instance.getProcessDefinitionKey() : "";
        String businessKey = instance == null ? null : instance.getBusinessKey();
        Map<String, Object> variables;
        if (instance != null) {
            variables = runtimeService.getVariables(piid);
        } else if (!piid.isBlank()) {
            // 办结/驳回后实例已删除，运行变量取不到；改从历史变量补齐，事件仍可带业务变量
            Map<String, Object> historicVars = new LinkedHashMap<>();
            historyService.createHistoricVariableInstanceQuery().processInstanceId(piid).list()
                    .forEach(v -> historicVars.put(v.getVariableName(), v.getValue()));
            variables = historicVars;
        } else {
            variables = Map.of();
        }
        if (instance == null) {
            if ((definitionKey == null || definitionKey.isBlank()) && task != null
                    && task.getProcessDefinitionId() != null) {
                String pdid = task.getProcessDefinitionId();
                int idx = pdid.indexOf(':');
                definitionKey = idx > 0 ? pdid.substring(0, idx) : pdid;
            }
            HistoricProcessInstance historic = piid.isBlank() ? null
                    : historyService.createHistoricProcessInstanceQuery().processInstanceId(piid).singleResult();
            if (historic != null) {
                businessKey = historic.getBusinessKey();
                if (definitionKey == null || definitionKey.isBlank()) {
                    definitionKey = historic.getProcessDefinitionKey();
                }
            }
        }
        outbox.publish(new ApprovalStatusEvent(
                java.util.UUID.randomUUID().toString(), type, piid,
                definitionKey == null ? "" : definitionKey,
                businessKey, task == null ? null : task.getId(),
                task == null ? null : task.getName(), task == null ? null : task.getAssignee(),
                action, status, operatorId(), operatorName(), variables, System.currentTimeMillis(),
                text(variables.get("bizType") == null ? variables.get("businessType") : variables.get("bizType"))),
                targetUrl());
    }

    private static void validateBusinessInsertFields(String bizId, String businessType, String businessKey,
                                                     String title, String applyUserId) {
        checkLength("bizId", bizId, 64);
        checkLength("businessType", businessType, 64);
        checkLength("businessKey", businessKey, 128);
        checkLength("title", title, 256);
        checkLength("applyUserId", applyUserId, 64);
    }

    private static void checkLength(String field, String value, int max) {
        if (value != null && value.length() > max) {
            throw new JetException("400", field + " 长度不能超过 " + max + " 个字符");
        }
    }

    private static String normalizeBusinessKey(String businessKey) {
        if (businessKey == null) return null;
        String value = businessKey.trim();
        return value.isBlank() ? null : value;
    }

    private static String text(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    String operatorId() {
        String userId = currentUserId();
        return userId == null || userId.isBlank() ? "system" : userId;
    }

    String operatorName() {
        JetIdentity identity = JetIdentity.current();
        if (identity != null && identity.userName() != null && !identity.userName().isBlank()) {
            return identity.userName();
        }
        com.cqcnihao.bigx.flowjet.common.FlowUser user =
                com.cqcnihao.bigx.flowjet.common.FlowUserContext.get();
        if (user != null) {
            if (user.getRealName() != null && !user.getRealName().isBlank()) {
                return user.getRealName();
            }
            if (user.getUsername() != null && !user.getUsername().isBlank()) {
                return user.getUsername();
            }
        }
        return operatorId();
    }

    String targetUrl() {
        return properties.getClientBaseUrl();
    }
}
