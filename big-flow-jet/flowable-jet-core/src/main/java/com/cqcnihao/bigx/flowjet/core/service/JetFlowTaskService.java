package com.cqcnihao.bigx.flowjet.core.service;

import com.cqcnihao.bigx.flowjet.common.FlowUser;
import com.cqcnihao.bigx.flowjet.common.FlowUserContext;
import com.cqcnihao.bigx.flowjet.common.JetBizException;
import com.cqcnihao.bigx.flowjet.common.event.ProcessStatusChangedEvent;
import com.cqcnihao.bigx.flowjet.common.event.ProcessStatusEnum;
import com.cqcnihao.bigx.flowjet.core.db.JetBizDao;
import com.cqcnihao.bigx.flowjet.core.messaging.JetFlowMsgSendService;
import org.flowable.bpmn.model.BpmnModel;
import org.flowable.bpmn.model.FlowElement;
import org.flowable.bpmn.model.UserTask;
import org.flowable.engine.HistoryService;
import org.flowable.engine.RepositoryService;
import org.flowable.engine.RuntimeService;
import org.flowable.engine.TaskService;
import org.flowable.engine.history.HistoricActivityInstance;
import org.flowable.engine.history.HistoricProcessInstance;
import org.flowable.engine.runtime.ProcessInstance;
import org.flowable.task.api.Task;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** 审批任务全集：对应 /flow_jet/task 的 19 个能力。 */
public class JetFlowTaskService {

    private static final int MAX_ADD_SIGN_TIMES = 3;

    private final TaskService taskService;
    private final RuntimeService runtimeService;
    private final RepositoryService repositoryService;
    private final HistoryService historyService;
    private final JetBizDao dao;
    private final JetFlowMsgSendService messenger;
    private int urgeIntervalMinutes = 5;

    public JetFlowTaskService(TaskService taskService, RuntimeService runtimeService,
                              RepositoryService repositoryService, HistoryService historyService,
                              JetBizDao dao, JetFlowMsgSendService messenger) {
        this.taskService = taskService;
        this.runtimeService = runtimeService;
        this.repositoryService = repositoryService;
        this.historyService = historyService;
        this.dao = dao;
        this.messenger = messenger;
    }

    /** 催办频控（分钟），0 表示不限制；由自动配置按 flowable-jet.urge-interval 注入。 */
    public void setUrgeIntervalMinutes(int minutes) { this.urgeIntervalMinutes = Math.max(0, minutes); }

    private Map<String, Task> todoTasks(String userId) {
        Map<String, Task> found = new LinkedHashMap<>();
        taskService.createTaskQuery().taskAssignee(userId).list().forEach(t -> found.put(t.getId(), t));
        taskService.createTaskQuery().taskCandidateUser(userId).list().forEach(t -> found.putIfAbsent(t.getId(), t));
        // 候选组任务：BPMN candidateGroups 对应 jet_group_user 中的分组归属
        List<String> groups = dao.listGroupCodesByUser(userId);
        if (!groups.isEmpty()) {
            taskService.createTaskQuery().taskCandidateGroupIn(groups).list()
                    .forEach(t -> found.putIfAbsent(t.getId(), t));
        }
        return found;
    }

    public List<Map<String, Object>> todoList(String userId, int pageNum, int pageSize) {
        return page(todoTasks(userId).values().stream().map(this::taskView).toList(), pageNum, pageSize);
    }

    public long todoCount(String userId) {
        return todoTasks(userId).size();
    }

    public String processInstanceIdOfTask(String taskId) {
        if (taskId == null || taskId.isBlank()) {
            throw new JetBizException(-1, "taskId 不能为空");
        }
        Task task = taskService.createTaskQuery().taskId(taskId).singleResult();
        if (task != null) return task.getProcessInstanceId();
        org.flowable.task.api.history.HistoricTaskInstance historic =
                historyService.createHistoricTaskInstanceQuery().taskId(taskId).singleResult();
        if (historic == null || historic.getProcessInstanceId() == null) {
            throw new JetBizException(-1, "任务不存在: " + taskId);
        }
        return historic.getProcessInstanceId();
    }

    /** 当前用户是否为该任务办理人/候选人/候选组成员，供 API 守卫复用。 */
    public boolean canHandle(String taskId, String userId) {
        Task task = task(taskId);
        if (userId.equals(task.getAssignee())) return true;
        if (!taskService.createTaskQuery().taskId(taskId).taskCandidateUser(userId).list().isEmpty()) return true;
        List<String> groups = dao.listGroupCodesByUser(userId);
        return !groups.isEmpty() && !taskService.createTaskQuery().taskId(taskId)
                .taskCandidateGroupIn(groups).list().isEmpty();
    }

    /** 按流程实例定位当前任务后判断办理权限，供打回等流程级接口使用。 */
    public boolean canHandleProcess(String processInstanceId, String userId) {
        List<Task> tasks = taskService.createTaskQuery().processInstanceId(processInstanceId).list();
        return tasks.size() == 1 && canHandle(tasks.get(0).getId(), userId);
    }

    /** 当前用户是否为流程发起人（含已结束流程的历史变量）。 */
    public boolean isInitiator(String processInstanceId, String userId) {
        Object initiator = processVariables(processInstanceId).get("initiator");
        return initiator != null && userId.equals(String.valueOf(initiator));
    }

    /** 当前用户是否可见该流程：发起人、办理/候选关系、关系人留痕。 */
    public boolean isVisible(String processInstanceId, String userId) {
        if (isInitiator(processInstanceId, userId)) return true;
        if (!taskService.createTaskQuery().processInstanceId(processInstanceId).taskAssignee(userId).list().isEmpty()) return true;
        if (!taskService.createTaskQuery().processInstanceId(processInstanceId).taskCandidateUser(userId).list().isEmpty()) return true;
        if (dao.countTaskRelation(processInstanceId, userId) > 0) return true;
        List<String> groups = dao.listGroupCodesByUser(userId);
        if (!groups.isEmpty() && !taskService.createTaskQuery().processInstanceId(processInstanceId)
                .taskCandidateGroupIn(groups).list().isEmpty()) return true;
        if (!historyService.createHistoricTaskInstanceQuery().processInstanceId(processInstanceId)
                .taskAssignee(userId).list().isEmpty()) return true;
        if (!historyService.createHistoricTaskInstanceQuery().processInstanceId(processInstanceId)
                .taskCandidateUser(userId).list().isEmpty()) return true;
        if (!historyService.createHistoricTaskInstanceQuery().processInstanceId(processInstanceId)
                .taskInvolvedUser(userId).list().isEmpty()) return true;
        return !groups.isEmpty() && !historyService.createHistoricTaskInstanceQuery()
                .processInstanceId(processInstanceId).taskInvolvedGroups(groups).list().isEmpty();
    }

    public List<Map<String, Object>> finishedList(String userId, int pageNum, int pageSize) {
        int size = Math.max(1, pageSize);
        long offsetLong = (long) (Math.max(1, pageNum) - 1) * size;
        if (offsetLong > Integer.MAX_VALUE) {
            return List.of();
        }
        int offset = (int) offsetLong;
        return historyService.createHistoricTaskInstanceQuery().taskAssignee(userId).finished()
                .orderByHistoricTaskInstanceEndTime().desc().listPage(offset, size).stream()
                .map(t -> Map.<String, Object>of("taskId", t.getId(),
                        "name", t.getName() == null ? "" : t.getName(),
                        "processInstanceId", t.getProcessInstanceId(),
                        "endTime", String.valueOf(t.getEndTime())))
                .toList();
    }

    public long finishedCount(String userId) {
        return historyService.createHistoricTaskInstanceQuery().taskAssignee(userId).finished().count();
    }

    /** 我发起的：含进行中与已结束实例（原实现只查运行时，驳回/撤回/办结后列表为空）。 */
    public List<Map<String, Object>> startByMeList(String userId, int pageNum, int pageSize) {
        int size = Math.max(1, pageSize);
        long offsetLong = (long) (Math.max(1, pageNum) - 1) * size;
        if (offsetLong > Integer.MAX_VALUE) {
            return List.of();
        }
        int offset = (int) offsetLong;
        return historyService.createHistoricProcessInstanceQuery().variableValueEquals("initiator", userId)
                .orderByProcessInstanceStartTime().desc().listPage(offset, size).stream()
                .map(p -> {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("processInstanceId", p.getId());
                    row.put("businessKey", p.getBusinessKey() == null ? "" : p.getBusinessKey());
                    row.put("processDefinitionKey", p.getProcessDefinitionKey() == null ? "" : p.getProcessDefinitionKey());
                    row.put("processName", p.getProcessDefinitionName() == null
                            ? (p.getProcessDefinitionKey() == null ? "" : p.getProcessDefinitionKey())
                            : p.getProcessDefinitionName());
                    row.put("startTime", p.getStartTime() == null ? "" : String.valueOf(p.getStartTime()));
                    row.put("endTime", p.getEndTime() == null ? "" : String.valueOf(p.getEndTime()));
                    row.put("ended", p.getEndTime() != null);
                    if (p.getEndTime() == null) {
                        List<Task> activeTasks = taskService.createTaskQuery().processInstanceId(p.getId()).list();
                        if (!activeTasks.isEmpty()) {
                            Task current = activeTasks.get(0);
                            row.put("taskId", current.getId());
                            row.put("currentTaskName", current.getName() == null ? "" : current.getName());
                            row.put("activeTaskCount", activeTasks.size());
                        }
                    }
                    return row;
                })
                .toList();
    }

    @Transactional
    public Map<String, Object> claim(String taskId, String userId) {
        Task task = task(taskId);
        if (userId == null || userId.isBlank()) {
            throw new JetBizException(-1, "认领人不能为空");
        }
        if (task.getAssignee() != null && !task.getAssignee().isBlank()) {
            // Flowable 对重复认领抛 FlowableTaskAlreadyClaimedException，落到接口层会变 500
            throw new JetBizException(-1, "任务已被认领: " + task.getAssignee());
        }
        taskService.claim(taskId, userId);
        dao.insertTasker(task.getProcessInstanceId(), taskId, userId, "CLAIM");
        return Map.of("taskId", taskId, "assignee", userId);
    }

    @Transactional
    public Map<String, Object> transfer(String taskId, String targetUserId) {
        Task task = task(taskId);
        if (targetUserId == null || targetUserId.isBlank() || targetUserId.equals(task.getAssignee())) {
            throw new JetBizException(-1, "转办目标人不能为空或与原办理人相同");
        }
        taskService.setAssignee(taskId, targetUserId);
        dao.insertTasker(task.getProcessInstanceId(), taskId, targetUserId, "TRANSFER");
        return Map.of("taskId", taskId, "to", targetUserId);
    }

    /** 发起人撤回。 */
    @Transactional
    public Map<String, Object> cancel(String processInstanceId, String reason) {
        if (runtimeService.createProcessInstanceQuery().processInstanceId(processInstanceId).singleResult() == null) {
            throw new JetBizException(-1, "流程实例不存在或已结束: " + processInstanceId);
        }
        assertInitiator(processInstanceId);
        runtimeService.deleteProcessInstance(processInstanceId, "CANCEL: " + reason);
        dao.finishBusiness(processInstanceId, ProcessStatusEnum.CANCEL.code());
        messenger.publish(event(processInstanceId, ProcessStatusEnum.CANCEL.code(), "CANCEL", reason));
        return Map.of("processInstanceId", processInstanceId, "status", "CANCELLED");
    }

    /** 前加签：用.delegateTask 实现，最多 3 层，未完成加签时禁止办结原任务。 */
    @Transactional
    public Map<String, Object> addSign(String taskId, String userId) {
        Task task = task(taskId);
        if (userId == null || userId.isBlank()) {
            throw new JetBizException(-1, "加签人不能为空");
        }
        if (task.getAssignee() == null || task.getAssignee().isBlank()) {
            // delegateTask 依赖 owner=assignee 回签；未认领任务无 assignee，回签会落到 null 导致后续异常
            throw new JetBizException(-1, "请先认领任务再加签");
        }
        if (task.getDelegationState() == org.flowable.task.api.DelegationState.PENDING) {
            throw new JetBizException(-1, "加签未回签，不能重复加签");
        }
        Object times = taskService.getVariableLocal(taskId, "jet.addSignTimes");
        int count = times == null ? 0 : ((Number) times).intValue();
        if (count >= MAX_ADD_SIGN_TIMES) {
            throw new JetBizException(-1, "加签次数超过上限 " + MAX_ADD_SIGN_TIMES);
        }
        // 必须先 setOwner 再 delegate：delegateTask 仅在 owner 为空时写入，转办过的任务否则回签给错人
        taskService.setOwner(taskId, task.getAssignee());
        taskService.delegateTask(taskId, userId);
        taskService.setVariableLocal(taskId, "jet.addSignTimes", count + 1);
        dao.insertTasker(task.getProcessInstanceId(), taskId, userId, "ADD_SIGN");
        return Map.of("taskId", taskId, "delegateTo", userId);
    }

    /** 可打回节点：历史已办结且非当前节点。 */
    public List<Map<String, Object>> rejectTargets(String taskId) {
        Task task = task(taskId);
        String piid = task.getProcessInstanceId();
        List<String> active = runtimeService.getActiveActivityIds(piid);
        Map<String, String> done = new LinkedHashMap<>();
        for (HistoricActivityInstance h : historyService.createHistoricActivityInstanceQuery()
                .processInstanceId(piid).activityType("userTask").finished()
                .orderByHistoricActivityInstanceStartTime().desc().list()) {
            if (!active.contains(h.getActivityId())) {
                done.putIfAbsent(h.getActivityId(), h.getActivityName());
            }
        }
        return done.entrySet().stream()
                .map(e -> Map.<String, Object>of("activityId", e.getKey(),
                        "name", e.getValue() == null ? "" : e.getValue())).toList();
    }

    /** 打回指定节点：归属、加签态、并行分支、伪造节点全部在服务层拦截。 */
    @Transactional
    public Map<String, Object> returnTask(String processInstanceId, String targetActivityId, String comment) {
        if (processInstanceId == null || processInstanceId.isBlank()) {
            throw new JetBizException(-1, "processInstanceId 不能为空");
        }
        if (targetActivityId == null || targetActivityId.isBlank()) {
            throw new JetBizException(-1, "targetActivityId 不能为空");
        }
        List<Task> tasks = taskService.createTaskQuery().processInstanceId(processInstanceId).list();
        if (tasks.size() != 1) {
            throw new JetBizException(-1, "并行分支不支持打回");
        }
        Task current = tasks.get(0);
        if (current.getDelegationState() == org.flowable.task.api.DelegationState.PENDING) {
            throw new JetBizException(-1, "加签未回签，不能打回");
        }
        ProcessInstance instance = runtimeService.createProcessInstanceQuery()
                .processInstanceId(processInstanceId).singleResult();
        if (instance == null) {
            throw new JetBizException(-1, "流程实例不存在");
        }
        BpmnModel model = repositoryService.getBpmnModel(instance.getProcessDefinitionId());
        FlowElement element = model.getFlowElement(targetActivityId);
        if (!(element instanceof UserTask)) {
            throw new JetBizException(-1, "目标节点不存在或非人工任务: " + targetActivityId);
        }
        if (runtimeService.getActiveActivityIds(processInstanceId).contains(targetActivityId)) {
            throw new JetBizException(-1, "目标节点已是当前节点");
        }
        boolean historicallyDone = historyService.createHistoricActivityInstanceQuery()
                .processInstanceId(processInstanceId).activityId(targetActivityId).finished().count() > 0;
        if (!historicallyDone) {
            throw new JetBizException(-1, "目标节点不是本流程历史已办结节点，禁止打回");
        }
        runtimeService.createChangeActivityStateBuilder().processInstanceId(processInstanceId)
                .moveActivityIdTo(current.getTaskDefinitionKey(), targetActivityId).changeState();
        messenger.publish(event(processInstanceId, ProcessStatusEnum.RETURN.code(), "RETURN", comment));
        return Map.of("processInstanceId", processInstanceId, "target", targetActivityId);
    }

    @Transactional
    public Map<String, Object> complete(String taskId, Map<String, Object> variables, String comment, boolean pass) {
        Task task = task(taskId);
        String piid = task.getProcessInstanceId();
        String taskName = task.getName();
        String assignee = task.getAssignee();
        taskService.addComment(taskId, piid, comment);
        // 加签（委派）任务：办结只做回签，不推进流程（对齐上游：PENDING 一律 resolveTask）
        if (task.getDelegationState() == org.flowable.task.api.DelegationState.PENDING) {
            taskService.resolveTask(taskId, Map.of("jetAction", "RESOLVE_PRE_SIGN"));
            dao.insertTasker(piid, taskId, operator(), "ADD_SIGN");
            return Map.of("taskId", taskId, "status", "RESOLVED");
        }
        Map<String, Object> vars = new java.util.HashMap<>(variables == null ? Map.of() : variables);
        // 网关审批变量注入：仅写 approved / jetAction，不再覆盖业务布尔变量
        com.cqcnihao.bigx.flowjet.core.support.JetGatewayVariables.inject(vars, pass,
                repositoryService.getBpmnModel(task.getProcessDefinitionId()));
        vars.put("jetAction", pass ? "APPROVE" : "REJECT");
        taskService.complete(taskId, vars);
        dao.insertTasker(piid, taskId, operator(), pass ? "APPROVE" : "REJECT");
        // 驳回：若 BPMN 未画驳回结束分支（complete 后实例仍在跑），直接终止（对齐上游语义）
        if (!pass && runtimeService.createProcessInstanceQuery().processInstanceId(piid).singleResult() != null) {
            runtimeService.deleteProcessInstance(piid, "REJECT: " + comment);
        }
        if (runtimeService.createProcessInstanceQuery().processInstanceId(piid).singleResult() == null) {
            dao.finishBusiness(piid, pass ? ProcessStatusEnum.PASS.code() : ProcessStatusEnum.BACK.code());
        }
        messenger.publish(event(piid,
                pass ? ProcessStatusEnum.PASS.code() : ProcessStatusEnum.BACK.code(),
                pass ? "PASS" : "BACK", comment, taskId, taskName, assignee));
        return Map.of("taskId", taskId, "status", pass ? "PASS" : "BACK");
    }

    public Map<String, Object> taskDetail(String taskId) {
        Task task = task(taskId);
        Map<String, Object> result = taskView(task);
        result.put("variables", taskService.getVariables(taskId));
        return result;
    }

    public Map<String, Object> approveDetail(String processInstanceId) {
        return detail(processInstanceId);
    }

    public Map<String, Object> bizApproveDetail(String bizId) {
        return bizApproveDetail(bizId, null);
    }

    /** bizType 为空时按 bizId 查（旧实现硬编码 "default"，非 default 业务类型查不到）。 */
    public Map<String, Object> bizApproveDetail(String bizId, String bizType) {
        if (bizId == null || bizId.isBlank()) {
            throw new JetBizException(-1, "bizId 不能为空");
        }
        Map<String, Object> business = bizType == null || bizType.isBlank()
                ? dao.getBusinessByBizId(bizId) : dao.getBusiness(bizId, bizType);
        return business == null ? Map.of() : detail(String.valueOf(business.get("process_instance_id")));
    }

    public List<Map<String, Object>> trace(String taskId) {
        // 任务办结后运行时查不到，需要回退历史任务实例，否则已结束流程无法查看流转轨迹
        Task task = taskService.createTaskQuery().taskId(taskId).singleResult();
        String piid;
        if (task != null) {
            piid = task.getProcessInstanceId();
        } else {
            org.flowable.task.api.history.HistoricTaskInstance historic =
                    historyService.createHistoricTaskInstanceQuery().taskId(taskId).singleResult();
            if (historic == null || historic.getProcessInstanceId() == null) {
                throw new JetBizException(-1, "任务不存在: " + taskId);
            }
            piid = historic.getProcessInstanceId();
        }
        return historyService.createHistoricActivityInstanceQuery()
                .processInstanceId(piid).list().stream()
                .filter(JetFlowTaskService::isTraceActivity)
                .sorted(Comparator.comparing(HistoricActivityInstance::getStartTime,
                        Comparator.nullsLast(Comparator.naturalOrder())))
                .map(h -> {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("activityId", h.getActivityId());
                    row.put("name", h.getActivityName() == null ? "" : h.getActivityName());
                    row.put("assignee", h.getAssignee() == null ? "" : h.getAssignee());
                    row.put("activityType", h.getActivityType() == null ? "" : h.getActivityType());
                    row.put("startTime", h.getStartTime() == null ? "" : String.valueOf(h.getStartTime()));
                    row.put("endTime", h.getEndTime() == null ? "" : String.valueOf(h.getEndTime()));
                    return row;
                })
                .toList();
    }

    /** 轨迹只展示真实节点：过滤连线与无名网关，避免时间线出现空节点。 */
    private static boolean isTraceActivity(HistoricActivityInstance activity) {
        String type = activity.getActivityType();
        if (type == null) return true;
        if ("sequenceFlow".equalsIgnoreCase(type)) return false;
        if (type.toLowerCase().endsWith("gateway")) {
            return activity.getActivityName() != null && !activity.getActivityName().isBlank();
        }
        return true;
    }

    /** 催办：仅发起人本人、流程进行中，按流程实例频控；只留痕不改业务状态、不发事件。 */
    @Transactional
    public Map<String, Object> urge(String taskId, String comment) {
        Task task = task(taskId);
        String piid = task.getProcessInstanceId();
        Object initiator = runtimeService.getVariable(piid, "initiator");
        String me = operator();
        if (initiator == null || !me.equals(String.valueOf(initiator))) {
            throw new JetBizException(-1, "仅发起人可催办");
        }
        if (runtimeService.createProcessInstanceQuery().processInstanceId(piid).singleResult() == null) {
            throw new JetBizException(-1, "流程已结束，不能催办");
        }
        int intervalMinutes = urgeIntervalMinutes;
        if (intervalMinutes > 0) {
            java.util.Date last = (java.util.Date) dao.lastTakerTime(piid, "URGE");
            if (last != null && System.currentTimeMillis() - last.getTime() < intervalMinutes * 60_000L) {
                throw new JetBizException(-1, "催办过于频繁，请 " + intervalMinutes + " 分钟后再试");
            }
        }
        runtimeService.setVariable(piid, "jetUrge", comment);
        dao.insertTasker(piid, taskId, me, "URGE");
        return Map.of("taskId", taskId, "urged", true);
    }

    public long startByMeCount(String userId) {
        return historyService.createHistoricProcessInstanceQuery()
                .variableValueEquals("initiator", userId).count();
    }

    public List<Map<String, Object>> ccList(String toUserId, int unreadOnly, int pageNum, int pageSize) {
        List<Map<String, Object>> raw = dao.listCc(toUserId, unreadOnly, pageNum, pageSize);
        List<Map<String, Object>> rows = new ArrayList<>(raw.size());
        for (Map<String, Object> item : raw) {
            Map<String, Object> row = new LinkedHashMap<>(item);
            String piid = row.get("process_instance_id") == null ? "" : String.valueOf(row.get("process_instance_id"));
            enrichCcProcess(row, piid);
            rows.add(row);
        }
        return rows;
    }

    private void enrichCcProcess(Map<String, Object> row, String piid) {
        row.put("process_name", "");
        row.put("title", "");
        if (piid.isBlank()) return;
        ProcessInstance runtime = runtimeService.createProcessInstanceQuery()
                .processInstanceId(piid).singleResult();
        if (runtime != null) {
            row.put("process_name", text(runtime.getProcessDefinitionName(), text(runtime.getProcessDefinitionKey(), "")));
            row.put("title", text(runtimeService.getVariable(piid, "title"), ""));
            return;
        }
        org.flowable.engine.history.HistoricProcessInstance historic =
                historyService.createHistoricProcessInstanceQuery().processInstanceId(piid).singleResult();
        if (historic == null) return;
        row.put("process_name", text(historic.getProcessDefinitionName(), text(historic.getProcessDefinitionKey(), "")));
        historyService.createHistoricVariableInstanceQuery().processInstanceId(piid)
                .variableName("title").list().stream().findFirst()
                .ifPresent(v -> row.put("title", text(v.getValue(), "")));
    }

    public long ccUnreadCount(String toUserId) {
        return dao.ccUnreadCount(toUserId);
    }

    @Transactional
    public Map<String, Object> ccAdd(String processInstanceId, String toUserId) {
        if (processInstanceId == null || processInstanceId.isBlank()
                || toUserId == null || toUserId.isBlank()) {
            throw new JetBizException(-1, "processInstanceId 与抄送人不能为空");
        }
        dao.addCc(processInstanceId, operator(), toUserId);
        return Map.of("processInstanceId", processInstanceId, "to", toUserId);
    }

    public long ccCount(String toUserId, int unreadOnly) {
        return dao.ccCount(toUserId, unreadOnly);
    }

    public int ccRead(String ccId) {
        return dao.markCcRead(ccId);
    }

    /** 标记抄送已读：校验记录归属，避免任意 ccId 被他人置为已读。 */
    public int ccRead(String ccId, String toUserId) {
        if (ccId == null || ccId.isBlank()) {
            throw new JetBizException(-1, "ccId 不能为空");
        }
        if (toUserId != null && !toUserId.isBlank() && dao.ccCountForUser(ccId.trim(), toUserId) == 0) {
            throw new JetBizException(-1, "抄送记录不存在或无权操作");
        }
        return dao.markCcRead(ccId.trim());
    }

    private Map<String, Object> detail(String processInstanceId) {
        ProcessInstance instance = runtimeService.createProcessInstanceQuery()
                .processInstanceId(processInstanceId).singleResult();
        if (instance != null) {
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("processInstanceId", processInstanceId);
            result.put("businessKey", instance.getBusinessKey() == null ? "" : instance.getBusinessKey());
            result.put("processDefinitionKey", instance.getProcessDefinitionKey() == null ? "" : instance.getProcessDefinitionKey());
            result.put("processName", instance.getProcessDefinitionName() == null
                    ? (instance.getProcessDefinitionKey() == null ? "" : instance.getProcessDefinitionKey())
                    : instance.getProcessDefinitionName());
            result.put("startTime", instance.getStartTime() == null ? "" : String.valueOf(instance.getStartTime()));
            result.put("ended", false);
            result.put("variables", runtimeService.getVariables(processInstanceId));
            result.put("tasks", taskService.createTaskQuery().processInstanceId(processInstanceId).list().stream()
                    .map(this::taskView).toList());
            return result;
        }
        // 已结束流程：审批详情（bizApproveDetail/approveDetail）办结后仍需可查，从历史表组装
        org.flowable.engine.history.HistoricProcessInstance historic =
                historyService.createHistoricProcessInstanceQuery()
                        .processInstanceId(processInstanceId).singleResult();
        if (historic == null) {
            throw new JetBizException(-1, "流程实例不存在: " + processInstanceId);
        }
        Map<String, Object> vars = new LinkedHashMap<>();
        historyService.createHistoricVariableInstanceQuery().processInstanceId(processInstanceId).list()
                .forEach(v -> vars.put(v.getVariableName(), v.getValue()));
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("processInstanceId", processInstanceId);
        result.put("businessKey", historic.getBusinessKey() == null ? "" : historic.getBusinessKey());
        result.put("processDefinitionKey", historic.getProcessDefinitionKey() == null ? "" : historic.getProcessDefinitionKey());
        result.put("processName", historic.getProcessDefinitionName() == null
                ? (historic.getProcessDefinitionKey() == null ? "" : historic.getProcessDefinitionKey())
                : historic.getProcessDefinitionName());
        result.put("startTime", historic.getStartTime() == null ? "" : String.valueOf(historic.getStartTime()));
        result.put("endTime", historic.getEndTime() == null ? "" : String.valueOf(historic.getEndTime()));
        result.put("ended", true);
        result.put("variables", vars);
        result.put("tasks", historyService.createHistoricTaskInstanceQuery()
                .processInstanceId(processInstanceId).finished()
                .orderByHistoricTaskInstanceEndTime().desc().list().stream()
                .map(t -> Map.<String, Object>of("taskId", t.getId(),
                        "name", t.getName() == null ? "" : t.getName(),
                        "assignee", t.getAssignee() == null ? "" : t.getAssignee(),
                        "endTime", t.getEndTime() == null ? "" : String.valueOf(t.getEndTime())))
                .toList());
        return result;
    }

    private Map<String, Object> taskView(Task task) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("taskId", task.getId());
        view.put("name", task.getName());
        view.put("processInstanceId", task.getProcessInstanceId());
        view.put("assignee", task.getAssignee() == null ? "" : task.getAssignee());
        view.put("createTime", String.valueOf(task.getCreateTime()));
        return view;
    }

    private Task task(String taskId) {
        if (taskId == null || taskId.isBlank()) {
            throw new JetBizException(-1, "taskId 不能为空");
        }
        Task task = taskService.createTaskQuery().taskId(taskId).singleResult();
        if (task == null) {
            throw new JetBizException(-1, "任务不存在: " + taskId);
        }
        return task;
    }

    private void assertInitiator(String processInstanceId) {
        Object initiator = runtimeService.getVariable(processInstanceId, "initiator");
        if (operator().equals(String.valueOf(initiator))) {
            return;
        }
        throw new JetBizException(-1, "仅发起人可撤回");
    }

    private ProcessStatusChangedEvent event(String piid, int status, String type, String comment) {
        return event(piid, status, type, comment, null, null, null);
    }

    private ProcessStatusChangedEvent event(String piid, int status, String type, String comment,
                                            String taskId, String taskName, String assignee) {
        Map<String, Object> business = dao.getBusinessByInstance(piid);
        Map<String, Object> vars = business == null ? processVariables(piid) : Map.of();
        Object bizType = business == null ? vars.get("bizType") : business.get("biz_type");
        if (bizType == null) {
            bizType = vars.get("businessType");
        }
        Object businessKey = business == null ? vars.get("businessKey") : business.get("business_key");
        Object bizId = business == null ? vars.get("bizId") : business.get("biz_id");
        if (bizId == null) {
            bizId = businessKey;
        }
        return new ProcessStatusChangedEvent(UUID.randomUUID().toString(), piid,
                text(bizType, "default"), text(businessKey, text(bizId, "")),
                text(bizId, ""), status, type, System.currentTimeMillis(), comment,
                taskId, taskName, assignee, definitionKey(piid));
    }

    private String definitionKey(String piid) {
        ProcessInstance runtime = runtimeService.createProcessInstanceQuery()
                .processInstanceId(piid).singleResult();
        if (runtime != null) {
            return runtime.getProcessDefinitionKey() == null ? "" : runtime.getProcessDefinitionKey();
        }
        HistoricProcessInstance historic = historyService.createHistoricProcessInstanceQuery()
                .processInstanceId(piid).singleResult();
        return historic == null || historic.getProcessDefinitionKey() == null
                ? "" : historic.getProcessDefinitionKey();
    }

    /** 老数据/未写业务单的流程：从运行时或历史变量兜底，避免事件 bizType 退化为 default。 */
    private Map<String, Object> processVariables(String piid) {
        Map<String, Object> vars = new LinkedHashMap<>();
        if (runtimeService.createProcessInstanceQuery().processInstanceId(piid).singleResult() != null) {
            vars.putAll(runtimeService.getVariables(piid));
            return vars;
        }
        historyService.createHistoricVariableInstanceQuery().processInstanceId(piid).list()
                .forEach(v -> vars.put(v.getVariableName(), v.getValue()));
        return vars;
    }

    private static String text(Object value, String fallback) {
        if (value == null || String.valueOf(value).isBlank()) {
            return fallback;
        }
        return String.valueOf(value);
    }

    private String operator() {
        FlowUser user = FlowUserContext.get();
        return user == null || user.idAsString() == null ? "system" : user.idAsString();
    }

    private static <T> List<T> page(List<T> all, int pageNum, int pageSize) {
        int size = Math.max(1, pageSize);
        // long 计算偏移，避免 pageNum 很大时 int 溢出成负数导致 subList 抛 IllegalArgumentException
        long fromLong = (long) (Math.max(1, pageNum) - 1) * size;
        int from = (int) Math.min(all.size(), fromLong);
        return new ArrayList<>(all.subList(from, Math.min(all.size(), from + size)));
    }
}
