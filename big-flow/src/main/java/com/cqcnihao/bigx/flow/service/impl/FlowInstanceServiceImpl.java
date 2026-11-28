package com.cqcnihao.bigx.flow.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.repository.AbstractRepository;
import com.cqcnihao.bigx.core.exception.BusinessException;
import com.cqcnihao.bigx.flow.dto.StartProcessRequest;
import com.cqcnihao.bigx.flow.entity.FlowApproval;
import com.cqcnihao.bigx.flow.entity.FlowDefinition;
import com.cqcnihao.bigx.flow.entity.FlowInstance;
import com.cqcnihao.bigx.flow.entity.FlowTask;
import com.cqcnihao.bigx.flow.mapper.FlowInstanceMapper;
import com.cqcnihao.bigx.flow.service.FlowApprovalService;
import com.cqcnihao.bigx.flow.service.FlowDefinitionService;
import com.cqcnihao.bigx.flow.service.FlowInstanceService;
import com.cqcnihao.bigx.flow.service.FlowNotificationService;
import com.cqcnihao.bigx.flow.service.FlowTaskService;
import com.cqcnihao.bigx.flow.vo.ProcessDiagramVO;
import lombok.extern.slf4j.Slf4j;
import org.flowable.engine.HistoryService;
import org.flowable.engine.RepositoryService;
import org.flowable.engine.RuntimeService;
import org.flowable.engine.TaskService;
import org.flowable.engine.history.HistoricActivityInstance;
import org.flowable.engine.history.HistoricProcessInstance;
import org.flowable.engine.repository.ProcessDefinition;
import org.flowable.engine.runtime.Execution;
import org.flowable.engine.runtime.ProcessInstance;
import org.flowable.identitylink.api.IdentityLink;
import org.flowable.task.api.Task;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 流程实例服务实现
 * 
 * @author bigweb
 */
@Slf4j
@Service
public class FlowInstanceServiceImpl extends AbstractRepository<FlowInstanceMapper, FlowInstance>
        implements FlowInstanceService {
    private final FlowInstanceMapper baseMapper;

    public FlowInstanceServiceImpl(FlowInstanceMapper baseMapper) {
        this.baseMapper = baseMapper;
    }

    @Override
    public FlowInstanceMapper getBaseMapper() {
        return baseMapper;
    }

    @Override
    public boolean saveBatch(java.util.Collection<FlowInstance> entityList, int batchSize) {
        entityList.forEach(this::save);
        return true;
    }

    @Override
    public boolean saveOrUpdateBatch(java.util.Collection<FlowInstance> entityList, int batchSize) {
        entityList.forEach(this::saveOrUpdate);
        return true;
    }

    @Override
    public boolean updateBatchById(java.util.Collection<FlowInstance> entityList, int batchSize) {
        entityList.forEach(this::updateById);
        return true;
    }

    @Autowired
    private RuntimeService runtimeService;

    @Autowired
    private RepositoryService repositoryService;

    @Autowired
    private HistoryService historyService;

    @Autowired
    private TaskService flowableTaskService;

    @Autowired
    private FlowDefinitionService flowDefinitionService;

    @Autowired
    @Lazy
    private FlowTaskService flowTaskService;

    @Autowired
    @Lazy
    private FlowApprovalService flowApprovalService;

    @Autowired
    private FlowNotificationService flowNotificationService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public FlowInstance startProcess(StartProcessRequest request) {
        // 查询流程定义
        FlowDefinition definition = flowDefinitionService.getById(request.getFlowDefinitionId());
        if (definition == null) {
            throw new BusinessException("404", "流程定义不存在");
        }
        if (definition.getStatus() != 1) {
            throw new BusinessException("400", "流程定义未发布或已停用，无法启动流程");
        }

        try {
            // 启动Flowable流程实例
            ProcessInstance processInstance = runtimeService.startProcessInstanceById(
                    definition.getProcessDefinitionId(),
                    request.getBusinessKey(),
                    request.getVariables()
            );

            try {
                // 保存流程实例记录
                FlowInstance instance = new FlowInstance()
                        .setFlowDefinitionId(definition.getId())
                        .setProcessInstanceId(processInstance.getId())
                        .setBusinessKey(request.getBusinessKey())
                        .setTitle(request.getTitle())
                        .setStartUserId(request.getStartUserId())
                        .setStartUserName(request.getStartUserName())
                        .setStartTime(LocalDateTime.now())
                        .setStatus(1) // 进行中
                        .setDeleted(0);

                save(instance);

                // 同步当前待办任务
                syncTasks(instance.getId(), processInstance.getId());

                log.info("启动流程实例成功: instanceId={}, processInstanceId={}",
                        instance.getId(), processInstance.getId());
                return instance;
            } catch (Exception e) {
                // 本地操作失败，补偿回退 Flowable 流程实例
                log.warn("本地操作失败，补偿回退 Flowable 流程: processInstanceId={}", processInstance.getId());
                try {
                    runtimeService.deleteProcessInstance(processInstance.getId(), "本地操作失败补偿回退: " + e.getMessage());
                } catch (Exception compensateEx) {
                    log.error("补偿回退 Flowable 失败: {}", compensateEx.getMessage());
                }
                throw e;
            }

        } catch (Exception e) {
            log.error("启动流程实例失败: flowDefinitionId={}", request.getFlowDefinitionId(), e);
            // S11：内部异常细节只进日志，客户端返回固定业务文案
            throw new BusinessException("500", "启动流程实例失败，请稍后重试");
        }
    }

    @Override
    public List<FlowInstance> listInstances(Long flowDefinitionId, Integer status, Long startUserId) {
        LambdaQueryWrapper<FlowInstance> wrapper = buildInstanceQueryWrapper(flowDefinitionId, status, startUserId);
        return list(wrapper);
    }

    /** 分页查询上限 */
    private static final int MAX_PAGE_SIZE = 200;

    @Override
    public IPage<FlowInstance> pageInstances(int current, int size, Long flowDefinitionId, Integer status, Long startUserId) {
        size = Math.min(size, MAX_PAGE_SIZE);
        LambdaQueryWrapper<FlowInstance> wrapper = buildInstanceQueryWrapper(flowDefinitionId, status, startUserId);
        return page(new Page<>(current, size), wrapper);
    }

    /**
     * 构建流程实例查询条件
     */
    private LambdaQueryWrapper<FlowInstance> buildInstanceQueryWrapper(Long flowDefinitionId, Integer status, Long startUserId) {
        LambdaQueryWrapper<FlowInstance> wrapper = new LambdaQueryWrapper<>();
        if (flowDefinitionId != null) {
            wrapper.eq(FlowInstance::getFlowDefinitionId, flowDefinitionId);
        }
        if (status != null) {
            wrapper.eq(FlowInstance::getStatus, status);
        }
        if (startUserId != null) {
            wrapper.eq(FlowInstance::getStartUserId, startUserId);
        }
        wrapper.orderByDesc(FlowInstance::getCreateTime);
        return wrapper;
    }

    @Override
    public List<FlowInstance> myInstances(Long userId, Integer status) {
        return listInstances(null, status, userId);
    }

    @Override
    public IPage<FlowInstance> pageInstances(int current, int size, Long flowDefinitionId, Integer status,
                                              Long startUserId, LocalDateTime startTimeFrom, LocalDateTime startTimeTo) {
        size = Math.min(size, MAX_PAGE_SIZE);
        LambdaQueryWrapper<FlowInstance> wrapper = buildInstanceQueryWrapper(flowDefinitionId, status, startUserId);
        if (startTimeFrom != null) {
            wrapper.ge(FlowInstance::getStartTime, startTimeFrom);
        }
        if (startTimeTo != null) {
            wrapper.le(FlowInstance::getStartTime, startTimeTo);
        }
        return page(new Page<>(current, size), wrapper);
    }

    @Override
    public IPage<FlowInstance> searchInstances(int current, int size, String keyword, Integer status) {
        size = Math.min(size, MAX_PAGE_SIZE);
        LambdaQueryWrapper<FlowInstance> wrapper = new LambdaQueryWrapper<>();
        if (keyword != null && !keyword.isBlank()) {
            wrapper.and(w -> w.like(FlowInstance::getTitle, keyword)
                    .or().like(FlowInstance::getBusinessKey, keyword)
                    .or().like(FlowInstance::getStartUserName, keyword)
                    .or().like(FlowInstance::getProcessInstanceId, keyword));
        }
        if (status != null) {
            wrapper.eq(FlowInstance::getStatus, status);
        }
        wrapper.orderByDesc(FlowInstance::getCreateTime);
        return page(new Page<>(current, size), wrapper);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void terminate(Long id, String reason) {
        FlowInstance instance = getById(id);
        if (instance == null) {
            throw new BusinessException("404", "流程实例不存在");
        }
        if (instance.getStatus() != 1) {
            throw new BusinessException("400", "只有进行中的流程实例可以终止");
        }

        try {
            // 删除Flowable流程实例
            runtimeService.deleteProcessInstance(instance.getProcessInstanceId(),
                    "流程终止: " + reason);

            // 更新实例状态
            instance.setStatus(3) // 已终止
                    .setEndTime(LocalDateTime.now());
            if (instance.getStartTime() != null) {
                instance.setDuration(java.time.Duration.between(
                        instance.getStartTime(), instance.getEndTime()).toMillis());
            }
            updateById(instance);

            // 更新相关任务状态
            LambdaQueryWrapper<FlowTask> taskWrapper = new LambdaQueryWrapper<>();
            taskWrapper.eq(FlowTask::getFlowInstanceId, id)
                    .eq(FlowTask::getStatus, 1);
            List<FlowTask> pendingTasks = flowTaskService.list(taskWrapper);
            for (FlowTask task : pendingTasks) {
                task.setStatus(0).setEndTime(LocalDateTime.now());
                flowTaskService.updateById(task);
            }

            log.info("终止流程实例成功: id={}", id);
        } catch (Exception e) {
            log.error("终止流程实例失败: id={}", id, e);
            // S11：内部异常细节只进日志，客户端返回固定业务文案
            throw new BusinessException("500", "终止流程实例失败，请稍后重试");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void suspend(Long id) {
        FlowInstance instance = getById(id);
        if (instance == null) {
            throw new BusinessException("404", "流程实例不存在");
        }
        if (instance.getStatus() != 1) {
            throw new BusinessException("400", "只有进行中的流程实例可以挂起");
        }

        try {
            runtimeService.suspendProcessInstanceById(instance.getProcessInstanceId());
            instance.setStatus(2); // 已挂起
            updateById(instance);
            log.info("挂起流程实例成功: id={}", id);
        } catch (Exception e) {
            log.error("挂起流程实例失败: id={}", id, e);
            // S11：内部异常细节只进日志，客户端返回固定业务文案
            throw new BusinessException("500", "挂起流程实例失败，请稍后重试");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void resume(Long id) {
        FlowInstance instance = getById(id);
        if (instance == null) {
            throw new BusinessException("404", "流程实例不存在");
        }
        if (instance.getStatus() != 2) {
            throw new BusinessException("400", "只有已挂起的流程实例可以恢复");
        }

        try {
            runtimeService.activateProcessInstanceById(instance.getProcessInstanceId());
            instance.setStatus(1); // 进行中
            updateById(instance);
            log.info("恢复流程实例成功: id={}", id);
        } catch (Exception e) {
            log.error("恢复流程实例失败: id={}", id, e);
            // S11：内部异常细节只进日志，客户端返回固定业务文案
            throw new BusinessException("500", "恢复流程实例失败，请稍后重试");
        }
    }

    @Override
    public ProcessDiagramVO getProcessDiagram(Long instanceId) {
        FlowInstance instance = getById(instanceId);
        if (instance == null) {
            throw new BusinessException("404", "流程实例不存在");
        }

        try {
            // 先尝试从 Runtime 获取（进行中的流程）
            String processDefinitionId = null;
            boolean isRunning = false;
            org.flowable.engine.runtime.ProcessInstance runtimeInstance =
                    runtimeService.createProcessInstanceQuery()
                            .processInstanceId(instance.getProcessInstanceId())
                            .singleResult();
            if (runtimeInstance != null) {
                processDefinitionId = runtimeInstance.getProcessDefinitionId();
                isRunning = true;
            } else {
                // 流程已完成/终止，从 History 获取
                HistoricProcessInstance historicInstance = historyService
                        .createHistoricProcessInstanceQuery()
                        .processInstanceId(instance.getProcessInstanceId())
                        .singleResult();
                if (historicInstance != null) {
                    processDefinitionId = historicInstance.getProcessDefinitionId();
                }
            }

            if (processDefinitionId == null) {
                throw new BusinessException("400", "无法找到流程定义信息");
            }

            // 获取BPMN XML
            ProcessDefinition processDefinition = repositoryService.createProcessDefinitionQuery()
                    .processDefinitionId(processDefinitionId)
                    .singleResult();

            InputStream bpmnStream = repositoryService.getResourceAsStream(
                    processDefinition.getDeploymentId(),
                    processDefinition.getResourceName()
            );
            String bpmnXml = new String(bpmnStream.readAllBytes(), StandardCharsets.UTF_8);

            // 获取已完成节点
            List<HistoricActivityInstance> historicActivities = historyService
                    .createHistoricActivityInstanceQuery()
                    .processInstanceId(instance.getProcessInstanceId())
                    .finished()
                    .list();
            List<String> completedNodeIds = historicActivities.stream()
                    .map(HistoricActivityInstance::getActivityId)
                    .distinct()
                    .collect(Collectors.toList());

            // 获取当前活动节点（仅进行中的流程才有）
            List<String> activeNodeIds = new ArrayList<>();
            List<ProcessDiagramVO.ActiveNode> activeNodes = new ArrayList<>();

            if (isRunning) {
                List<Execution> executions = runtimeService.createExecutionQuery()
                        .processInstanceId(instance.getProcessInstanceId())
                        .list();

                for (Execution execution : executions) {
                    List<String> activities = runtimeService.getActiveActivityIds(execution.getId());
                    activeNodeIds.addAll(activities);

                    // 获取当前任务信息
                    List<Task> tasks = flowableTaskService.createTaskQuery()
                            .executionId(execution.getId())
                            .list();
                    for (Task task : tasks) {
                        // 通过IdentityLink获取候选信息
                        List<IdentityLink> identityLinks = flowableTaskService.getIdentityLinksForTask(task.getId());
                        String candidateUsers = identityLinks.stream()
                                .filter(il -> "candidate".equals(il.getType()) && il.getUserId() != null)
                                .map(IdentityLink::getUserId)
                                .collect(Collectors.joining(","));
                        String candidateGroups = identityLinks.stream()
                                .filter(il -> "candidate".equals(il.getType()) && il.getGroupId() != null)
                                .map(IdentityLink::getGroupId)
                                .collect(Collectors.joining(","));

                        ProcessDiagramVO.ActiveNode node = new ProcessDiagramVO.ActiveNode()
                                .setNodeId(task.getTaskDefinitionKey())
                                .setNodeName(task.getName())
                                .setNodeType("userTask")
                                .setAssignee(task.getAssignee())
                                .setCandidateUsers(candidateUsers.isEmpty() ? null : candidateUsers)
                                .setCandidateGroups(candidateGroups.isEmpty() ? null : candidateGroups);
                        activeNodes.add(node);
                    }
                }
            }

            FlowDefinition definition = flowDefinitionService.getById(instance.getFlowDefinitionId());

            return new ProcessDiagramVO()
                    .setFlowDefinitionId(instance.getFlowDefinitionId())
                    .setFlowName(definition != null ? definition.getFlowName() : null)
                    .setFlowCode(definition != null ? definition.getFlowCode() : null)
                    .setBpmnXml(bpmnXml)
                    .setActiveNodeIds(activeNodeIds.stream().distinct().collect(Collectors.toList()))
                    .setCompletedNodeIds(completedNodeIds)
                    .setActiveNodes(activeNodes);

        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("获取流程图失败: instanceId={}", instanceId, e);
            // S11：内部异常细节只进日志，客户端返回固定业务文案
            throw new BusinessException("500", "获取流程图失败，请稍后重试");
        }
    }

    @Override
    public List<FlowApproval> getApprovalHistory(Long instanceId) {
        LambdaQueryWrapper<FlowApproval> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FlowApproval::getFlowInstanceId, instanceId)
                .orderByAsc(FlowApproval::getCreateTime);
        return flowApprovalService.list(wrapper);
    }

    /**
     * 同步Flowable任务到本地数据库
     */
    private void syncTasks(Long flowInstanceId, String processInstanceId) {
        List<Task> tasks = flowableTaskService.createTaskQuery()
                .processInstanceId(processInstanceId)
                .list();

        for (Task task : tasks) {
            FlowTask flowTask = new FlowTask()
                    .setFlowInstanceId(flowInstanceId)
                    .setTaskId(task.getId())
                    .setTaskName(task.getName())
                    .setTaskKey(task.getTaskDefinitionKey())
                    .setAssignee(task.getAssignee())
                    .setStartTime(LocalDateTime.now())
                    .setStatus(task.getAssignee() != null ? 2 : 1) // 有办理人=已拾取，无=待办理
                    .setDeleted(0);

            // 通过IdentityLink获取候选信息
            List<IdentityLink> identityLinks = flowableTaskService.getIdentityLinksForTask(task.getId());
            String candidateUsers = identityLinks.stream()
                    .filter(il -> "candidate".equals(il.getType()) && il.getUserId() != null)
                    .map(IdentityLink::getUserId)
                    .collect(Collectors.joining(","));
            String candidateGroups = identityLinks.stream()
                    .filter(il -> "candidate".equals(il.getType()) && il.getGroupId() != null)
                    .map(IdentityLink::getGroupId)
                    .collect(Collectors.joining(","));
            if (!candidateUsers.isEmpty()) {
                flowTask.setCandidateUsers(candidateUsers);
            }
            if (!candidateGroups.isEmpty()) {
                flowTask.setCandidateGroups(candidateGroups);
            }

            flowTaskService.save(flowTask);
        }
    }

    @Override
    public void urge(Long instanceId, String urgerId, String urgerName, String message) {
        FlowInstance instance = getById(instanceId);
        if (instance == null) {
            throw new BusinessException("404", "流程实例不存在");
        }
        if (instance.getStatus() != 1) {
            throw new BusinessException("400", "只能催办进行中的流程实例");
        }

        // 查找当前待办任务
        List<FlowTask> pendingTasks = flowTaskService.list(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<FlowTask>()
                        .eq(FlowTask::getFlowInstanceId, instanceId)
                        .in(FlowTask::getStatus, 1, 2));

        if (pendingTasks.isEmpty()) {
            throw new BusinessException("400", "当前没有待办任务可以催办");
        }

        // 向每个待办任务的办理人发送催办通知
        for (FlowTask task : pendingTasks) {
            String assignee = task.getAssignee();
            if (assignee != null && !assignee.isEmpty()) {
                flowNotificationService.sendUrgeNotification(
                        assignee, task.getTaskName(), urgerName, message,
                        instanceId, task.getTaskId());
            }
        }

        log.info("催办成功: instanceId={}, urgerName={}", instanceId, urgerName);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void withdraw(Long instanceId, String userId, String reason) {
        FlowInstance instance = getById(instanceId);
        if (instance == null) {
            throw new BusinessException("404", "流程实例不存在");
        }
        if (instance.getStatus() != 1) {
            throw new BusinessException("400", "只能撤回进行中的流程实例");
        }

        // 校验撤回操作人必须为流程发起人
        if (instance.getStartUserId() != null
                && !String.valueOf(instance.getStartUserId()).equals(userId)) {
            throw new BusinessException("400", "仅流程发起人可撤回流程");
        }

        // 检查是否有审批记录（如果有审批记录说明已经有人审批过，不能撤回）
        long approvalCount = flowApprovalService.count(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<FlowApproval>()
                        .eq(FlowApproval::getFlowInstanceId, instanceId)
                        .in(FlowApproval::getAction, "approve", "reject"));
        if (approvalCount > 0) {
            throw new BusinessException("400", "流程已被审批，无法撤回");
        }

        try {
            // 删除Flowable流程实例
            runtimeService.deleteProcessInstance(instance.getProcessInstanceId(),
                    "流程撤回: " + reason);

            // 更新实例状态
            instance.setStatus(3) // 已终止
                    .setEndTime(LocalDateTime.now());
            if (instance.getStartTime() != null) {
                instance.setDuration(java.time.Duration.between(
                        instance.getStartTime(), instance.getEndTime()).toMillis());
            }
            updateById(instance);

            // 更新相关任务状态
            List<FlowTask> pendingTasks = flowTaskService.list(
                    new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<FlowTask>()
                            .eq(FlowTask::getFlowInstanceId, instanceId)
                            .eq(FlowTask::getStatus, 1));
            for (FlowTask task : pendingTasks) {
                task.setStatus(0).setEndTime(LocalDateTime.now());
                flowTaskService.updateById(task);
            }

            log.info("撤回流程实例成功: instanceId={}", instanceId);
        } catch (Exception e) {
            log.error("撤回流程实例失败: instanceId={}", instanceId, e);
            // S11：内部异常细节只进日志，客户端返回固定业务文案
            throw new BusinessException("500", "撤回流程实例失败，请稍后重试");
        }
    }
}