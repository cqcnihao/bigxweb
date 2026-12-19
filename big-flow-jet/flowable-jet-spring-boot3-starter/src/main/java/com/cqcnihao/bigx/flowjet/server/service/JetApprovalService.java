package com.cqcnihao.bigx.flowjet.server.service;

import com.cqcnihao.bigx.flowjet.common.event.ProcessStatusEnum;
import com.cqcnihao.bigx.flowjet.server.event.ApprovalStatusEvent;
import com.cqcnihao.bigx.flowjet.server.event.JetOutboxStore;
import com.cqcnihao.bigx.flowjet.server.support.JetException;
import org.flowable.bpmn.model.BpmnModel;
import org.flowable.bpmn.model.FlowElement;
import org.flowable.bpmn.model.UserTask;
import org.flowable.engine.HistoryService;
import org.flowable.engine.RepositoryService;
import org.flowable.engine.RuntimeService;
import org.flowable.engine.TaskService;
import org.flowable.engine.history.HistoricProcessInstance;
import org.flowable.engine.repository.ProcessDefinition;
import org.flowable.engine.runtime.ProcessInstance;
import org.flowable.task.api.Task;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 审批动作：通过/驳回/转办/前加签/加签回签/撤回/打回指定节点。
 * 边界规则（并行分支、加签未回签、伪造目标节点）在服务层统一拦截。
 */
public class JetApprovalService {

    private final TaskService taskService;
    private final RuntimeService runtimeService;
    private final HistoryService historyService;
    private final RepositoryService repositoryService;
    private final JetProcessService processService;
    private final JetOutboxStore outbox;

    public JetApprovalService(TaskService taskService, RuntimeService runtimeService, HistoryService historyService,
                              RepositoryService repositoryService, JetProcessService processService,
                              JetOutboxStore outbox) {
        this.taskService = taskService;
        this.runtimeService = runtimeService;
        this.historyService = historyService;
        this.repositoryService = repositoryService;
        this.processService = processService;
        this.outbox = outbox;
    }

    @Transactional
    public Map<String, Object> approve(String taskId, Map<String, Object> variables, String comment) {
        Task task = visibleTask(taskId);
        processService.assertCanHandle(task);
        assertNoPendingPreSign(task);
        taskService.addComment(taskId, task.getProcessInstanceId(), comment == null ? "同意" : comment);
        Map<String, Object> vars = new HashMap<>(variables == null ? Map.of() : variables);
        // 网关布尔条件变量注入（对齐上游）：${approved == true} 等条件也能正确路由
        com.cqcnihao.bigx.flowjet.core.support.JetGatewayVariables.inject(vars, true,
                repositoryService.getBpmnModel(task.getProcessDefinitionId()));
        vars.put("jetAction", "APPROVE");
        taskService.complete(taskId, vars);
        emit(ApprovalStatusEvent.TYPE_TASK_COMPLETED, task, "APPROVE", "APPROVED");
        finishIfNoTask(task.getProcessInstanceId(), "APPROVED");
        return Map.of("taskId", taskId, "action", "APPROVE", "status", "APPROVED");
    }

    @Transactional
    public Map<String, Object> reject(String taskId, String reason) {
        Task task = visibleTask(taskId);
        processService.assertCanHandle(task);
        assertNoPendingPreSign(task);
        String piid = task.getProcessInstanceId();
        taskService.addComment(taskId, piid, "驳回: " + reason);
        Map<String, Object> vars = new HashMap<>();
        // 与 approve 一致：注入网关布尔条件变量，${approved == true} 驳回也能正确路由
        com.cqcnihao.bigx.flowjet.core.support.JetGatewayVariables.inject(vars, false,
                repositoryService.getBpmnModel(task.getProcessDefinitionId()));
        vars.put("jetAction", "REJECT");
        vars.put("jetRejectReason", reason);
        taskService.complete(taskId, vars);
        emit(ApprovalStatusEvent.TYPE_PROCESS_CANCELLED, task, "REJECT", "REJECTED");
        // BPMN 已有驳回结束分支时 complete 后实例已结束，无条件 delete 会抛实例不存在
        if (runtimeService.createProcessInstanceQuery().processInstanceId(piid).singleResult() != null) {
            runtimeService.deleteProcessInstance(piid, "REJECT: " + reason);
        }
        processService.finishBusiness(piid, ProcessStatusEnum.BACK.code());
        return Map.of("taskId", taskId, "action", "REJECT", "status", "REJECTED");
    }

    @Transactional
    public Map<String, Object> transfer(String taskId, String targetUserId, String comment) {
        Task task = visibleTask(taskId);
        processService.assertCanHandle(task);
        if (targetUserId == null || targetUserId.isBlank() || targetUserId.equals(task.getAssignee())) {
            throw new JetException("400", "转办目标人不能为空或与原办理人相同");
        }
        assertNoPendingPreSign(task);
        String from = task.getAssignee();
        taskService.addComment(taskId, task.getProcessInstanceId(), "转办: " + comment);
        taskService.setAssignee(taskId, targetUserId);
        // 重新查询任务：事件里的 assignee 应为转办后的目标人，而不是转办前的旧对象
        Task updated = taskService.createTaskQuery().taskId(taskId).singleResult();
        emit(ApprovalStatusEvent.TYPE_TASK_CREATED, updated == null ? task : updated, "TRANSFER", "PENDING");
        return Map.of("taskId", taskId, "from", from == null ? "" : from, "to", targetUserId);
    }

    /** 前加签：新任务先办理，原任务加 jet.preSignPending 标记，回签前禁止通过/转办/打回。 */
    @Transactional
    public Map<String, Object> addPreApprover(String taskId, String userId, String comment) {
        Task task = visibleTask(taskId);
        processService.assertCanHandle(task);
        assertNoPendingPreSign(task);
        if (userId == null || userId.isBlank()) {
            throw new JetException("400", "加签人不能为空");
        }
        if (task.getAssignee() == null || task.getAssignee().isBlank()) {
            // 未认领任务没有 owner，回签时会丢失办理人；先要求认领
            throw new JetException("409", "请先认领任务再加签");
        }
        // 必须先 setOwner 再 delegate，避免转办过的任务回签给错人
        taskService.setOwner(taskId, task.getAssignee());
        taskService.delegateTask(taskId, userId);
        taskService.setVariableLocal(taskId, "jet.preSignPending", true);
        taskService.setVariableLocal(taskId, "jet.preSignFor", taskId);
        taskService.addComment(taskId, task.getProcessInstanceId(), "前加签: " + comment);
        // delegateTask 后同一 taskId 的办理人变为被加签人，需重查以让事件带正确的 assignee
        Task delegated = taskService.createTaskQuery().taskId(taskId).singleResult();
        emit(ApprovalStatusEvent.TYPE_TASK_CREATED, delegated == null ? task : delegated,
                "ADD_PRE_APPROVER", "PENDING");
        return Map.of("preTaskId", taskId, "originTaskId", taskId, "delegateTo", userId);
    }

    /** 加签回签：完成后解锁原任务。 */
    @Transactional
    public Map<String, Object> resolvePreSign(String preTaskId, String comment) {
        Task pre = visibleTask(preTaskId);
        processService.assertCanHandle(pre);
        if (pre.getDelegationState() != org.flowable.task.api.DelegationState.PENDING) {
            throw new JetException("400", "该任务不是待回签的加签任务");
        }
        taskService.addComment(preTaskId, pre.getProcessInstanceId(), "加签完成: " + comment);
        taskService.resolveTask(preTaskId, Map.of("jetAction", "RESOLVE_PRE_SIGN"));
        taskService.setVariableLocal(preTaskId, "jet.preSignPending", false);
        Task resolved = taskService.createTaskQuery().taskId(preTaskId).singleResult();
        emit(ApprovalStatusEvent.TYPE_TASK_COMPLETED, resolved == null ? pre : resolved,
                "RESOLVE_PRE_SIGN", "APPROVED");
        return Map.of("taskId", preTaskId, "status", "RESOLVED");
    }

    /** 打回到指定节点：校验节点存在、非当前节点、无并行分支、加签已回签。 */
    @Transactional
    public Map<String, Object> rollbackToNode(String processInstanceId, String targetActivityId, String comment) {
        if (processInstanceId == null || processInstanceId.isBlank()) {
            throw new JetException("400", "processInstanceId 不能为空");
        }
        processService.assertVisible(processInstanceId);
        ProcessInstance instance = runtimeService.createProcessInstanceQuery()
                .processInstanceId(processInstanceId).singleResult();
        if (instance == null) {
            throw new JetException("404", "流程实例不存在");
        }
        List<Task> tasks = taskService.createTaskQuery().processInstanceId(processInstanceId).list();
        if (tasks.size() != 1) {
            throw new JetException("409", "并行分支不支持打回，请先处理到单任务节点");
        }
        Task current = tasks.get(0);
        processService.assertCanHandle(current);
        assertNoPendingPreSign(current);
        validateTargetNode(instance, targetActivityId);

        runtimeService.createChangeActivityStateBuilder()
                .processInstanceId(processInstanceId)
                .moveActivityIdTo(current.getTaskDefinitionKey(), targetActivityId)
                .changeState();
        taskService.addComment(current.getId(), processInstanceId, "打回: " + comment);
        // changeState 已删除旧任务并在目标节点生成新任务，事件应携带新任务 id
        List<Task> created = taskService.createTaskQuery().processInstanceId(processInstanceId).list();
        Task targetTask = created.size() == 1 ? created.get(0) : current;
        emit(ApprovalStatusEvent.TYPE_TASK_CREATED, targetTask, "ROLLBACK", "PENDING");
        return Map.of("processInstanceId", processInstanceId, "targetActivityId", targetActivityId);
    }

    private Task visibleTask(String taskId) {
        Task task = taskService.createTaskQuery().taskId(taskId).singleResult();
        if (task == null) {
            throw new JetException("404", "任务不存在: " + taskId);
        }
        processService.assertVisible(task.getProcessInstanceId());
        return task;
    }

    private void assertNoPendingPreSign(Task task) {
        Object pending = taskService.getVariableLocal(task.getId(), "jet.preSignPending");
        if (Boolean.TRUE.equals(pending)) {
            throw new JetException("409", "加签未回签，不能执行当前操作");
        }
    }

    /** 伪造目标节点拦截：必须是 BPMN 中的 UserTask，且不是当前活动节点。 */
    private void validateTargetNode(ProcessInstance instance, String targetActivityId) {
        if (targetActivityId == null || targetActivityId.isBlank()) {
            throw new JetException("400", "目标节点不能为空");
        }
        ProcessDefinition definition = repositoryService.createProcessDefinitionQuery()
                .processDefinitionId(instance.getProcessDefinitionId()).singleResult();
        BpmnModel model = repositoryService.getBpmnModel(definition.getId());
        FlowElement element = model.getFlowElement(targetActivityId);
        if (!(element instanceof UserTask)) {
            throw new JetException("400", "目标节点不存在或非人工任务: " + targetActivityId);
        }
        if (runtimeService.getActiveActivityIds(instance.getId()).contains(targetActivityId)) {
            throw new JetException("409", "目标节点已是当前节点");
        }
        // 只能打回历史已办结节点，防止跳转到尚未执行的未来节点
        boolean historicallyDone = historyService.createHistoricActivityInstanceQuery()
                .processInstanceId(instance.getId()).activityId(targetActivityId).finished().count() > 0;
        if (!historicallyDone) {
            throw new JetException("400", "目标节点不是本流程历史已办结节点，禁止打回");
        }
    }

    private void finishIfNoTask(String processInstanceId, String status) {
        ProcessInstance instance = runtimeService.createProcessInstanceQuery()
                .processInstanceId(processInstanceId).singleResult();
        if (instance == null) {
            processService.finishBusiness(processInstanceId, ProcessStatusEnum.PASS.code());
            HistoricProcessInstance historic = historyService.createHistoricProcessInstanceQuery()
                    .processInstanceId(processInstanceId).singleResult();
            String definitionKey = historic == null || historic.getProcessDefinitionKey() == null
                    ? "" : historic.getProcessDefinitionKey();
            String businessKey = historic == null || historic.getBusinessKey() == null
                    ? "" : historic.getBusinessKey();
            Map<String, Object> vars = new java.util.LinkedHashMap<>();
            historyService.createHistoricVariableInstanceQuery().processInstanceId(processInstanceId).list()
                    .forEach(v -> vars.put(v.getVariableName(), v.getValue()));
            outbox.publish(new ApprovalStatusEvent(
                    java.util.UUID.randomUUID().toString(), ApprovalStatusEvent.TYPE_PROCESS_FINISHED,
                    processInstanceId, definitionKey, businessKey, null, null, null, "FINISH", status,
                    processService.operatorId(), processService.operatorName(),
                    vars, System.currentTimeMillis(),
                    vars.get("bizType") == null ? null : String.valueOf(vars.get("bizType"))),
                    processService.targetUrl());
        }
    }

    private void emit(String type, Task task, String action, String status) {
        processService.publish(type, runtimeService.createProcessInstanceQuery()
                .processInstanceId(task.getProcessInstanceId()).singleResult(), task, action, status);
    }
}
