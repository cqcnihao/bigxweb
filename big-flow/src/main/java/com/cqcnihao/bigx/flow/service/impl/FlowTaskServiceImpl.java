package com.cqcnihao.bigx.flow.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.repository.AbstractRepository;
import com.cqcnihao.bigx.core.exception.BusinessException;
import com.cqcnihao.bigx.flow.dto.AddSignRequest;
import com.cqcnihao.bigx.flow.dto.BatchCompleteTaskRequest;
import com.cqcnihao.bigx.flow.dto.CompleteTaskRequest;
import com.cqcnihao.bigx.flow.dto.RejectRequest;
import com.cqcnihao.bigx.flow.dto.TransferTaskRequest;
import com.cqcnihao.bigx.flow.entity.FlowApproval;
import com.cqcnihao.bigx.flow.entity.FlowInstance;
import com.cqcnihao.bigx.flow.entity.FlowTask;
import com.cqcnihao.bigx.flow.mapper.FlowTaskMapper;
import com.cqcnihao.bigx.flow.service.FlowApprovalService;
import com.cqcnihao.bigx.flow.service.FlowInstanceService;
import com.cqcnihao.bigx.flow.service.FlowNotificationService;
import com.cqcnihao.bigx.flow.service.FlowTaskService;
import com.cqcnihao.bigx.flow.service.DistributedLockService;
import com.cqcnihao.bigx.flow.vo.BatchOperationResult;
import lombok.extern.slf4j.Slf4j;
import org.flowable.engine.RuntimeService;
import org.flowable.engine.TaskService;
import org.flowable.identitylink.api.IdentityLink;
import org.flowable.task.api.Task;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 流程任务服务实现
 * 
 * @author bigweb
 */
@Slf4j
@Service
public class FlowTaskServiceImpl extends AbstractRepository<FlowTaskMapper, FlowTask>
        implements FlowTaskService {
    private final FlowTaskMapper baseMapper;

    public FlowTaskServiceImpl(FlowTaskMapper baseMapper) {
        this.baseMapper = baseMapper;
    }

    @Override
    public FlowTaskMapper getBaseMapper() {
        return baseMapper;
    }

    @Override
    public boolean saveBatch(java.util.Collection<FlowTask> entityList, int batchSize) {
        entityList.forEach(this::save);
        return true;
    }

    @Override
    public boolean saveOrUpdateBatch(java.util.Collection<FlowTask> entityList, int batchSize) {
        entityList.forEach(this::saveOrUpdate);
        return true;
    }

    @Override
    public boolean updateBatchById(java.util.Collection<FlowTask> entityList, int batchSize) {
        entityList.forEach(this::updateById);
        return true;
    }

    @Autowired
    private TaskService flowableTaskService;

    @Autowired
    private RuntimeService runtimeService;

    @Autowired
    @Lazy
    private FlowInstanceService flowInstanceService;

    @Autowired
    @Lazy
    private FlowApprovalService flowApprovalService;

    @Autowired
    private FlowNotificationService flowNotificationService;

    @Autowired
    private DistributedLockService distributedLockService;

    @Override
    public List<FlowTask> pendingTasks(String assignee) {
        LambdaQueryWrapper<FlowTask> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FlowTask::getAssignee, assignee)
                .in(FlowTask::getStatus, 1, 2) // 待办理、已拾取
                .orderByAsc(FlowTask::getCreateTime);
        return list(wrapper);
    }

    /** 分页查询上限 */
    private static final int MAX_PAGE_SIZE = 200;

    @Override
    public IPage<FlowTask> pagePendingTasks(int pageNum, int pageSize, String assignee) {
        pageSize = Math.min(pageSize, MAX_PAGE_SIZE);
        LambdaQueryWrapper<FlowTask> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FlowTask::getAssignee, assignee)
                .in(FlowTask::getStatus, 1, 2) // 待办理、已拾取
                .orderByAsc(FlowTask::getCreateTime);
        return page(new Page<>(pageNum, pageSize), wrapper);
    }

    @Override
    public IPage<FlowTask> pageCompletedTasks(int pageNum, int pageSize, String assignee) {
        pageSize = Math.min(pageSize, MAX_PAGE_SIZE);
        LambdaQueryWrapper<FlowTask> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FlowTask::getAssignee, assignee)
                .eq(FlowTask::getStatus, 0) // 已完成
                .orderByDesc(FlowTask::getEndTime);
        return page(new Page<>(pageNum, pageSize), wrapper);
    }

    @Override
    public List<FlowTask> claimableTasks(String userId) {
        LambdaQueryWrapper<FlowTask> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FlowTask::getStatus, 1) // 待办理（未分配办理人，在候选列表中）
                .like(FlowTask::getCandidateUsers, userId)
                .orderByAsc(FlowTask::getCreateTime);
        return list(wrapper);
    }

    @Override
    public IPage<FlowTask> pageClaimableTasks(int pageNum, int pageSize, String userId) {
        pageSize = Math.min(pageSize, MAX_PAGE_SIZE);
        LambdaQueryWrapper<FlowTask> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FlowTask::getStatus, 1)
                .like(FlowTask::getCandidateUsers, userId)
                .orderByAsc(FlowTask::getCreateTime);
        return page(new Page<>(pageNum, pageSize), wrapper);
    }

    @Override
    public List<FlowTask> completedTasks(String assignee) {
        LambdaQueryWrapper<FlowTask> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FlowTask::getAssignee, assignee)
                .eq(FlowTask::getStatus, 0) // 已完成
                .orderByDesc(FlowTask::getEndTime);
        return list(wrapper);
    }

    @Override
    public List<FlowTask> instanceTasks(Long flowInstanceId) {
        LambdaQueryWrapper<FlowTask> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FlowTask::getFlowInstanceId, flowInstanceId)
                .orderByAsc(FlowTask::getCreateTime);
        return list(wrapper);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void claimTask(String taskId, String userId, String userName) {
        FlowTask flowTask = getTaskByTaskId(taskId);

        try {
            // Flowable拾取任务
            flowableTaskService.claim(taskId, userId);

            try {
                // 更新本地记录
                flowTask.setAssignee(userId)
                        .setAssigneeName(userName)
                        .setClaimTime(LocalDateTime.now())
                        .setStatus(2); // 已拾取
                updateById(flowTask);
            } catch (Exception e) {
                // 本地失败，回退 Flowable 拾取
                try { flowableTaskService.setAssignee(taskId, null); } catch (Exception ce) { log.error("补偿回退 claim 失败", ce); }
                throw e;
            }

            log.info("拾取任务成功: taskId={}, userId={}", taskId, userId);
        } catch (Exception e) {
            log.error("拾取任务失败: taskId={}", taskId, e);
            throw new BusinessException("500", "拾取任务失败: " + e.getMessage());
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void unclaimTask(String taskId, String userId) {
        FlowTask flowTask = getTaskByTaskId(taskId);

        // 校验当前用户是否为该任务的办理人，防止越权归还他人任务
        if (flowTask.getAssignee() != null
                && !String.valueOf(flowTask.getAssignee()).equals(userId)) {
            throw new BusinessException("403", "$1");
        }

        try {
            // Flowable归还任务
            flowableTaskService.setAssignee(taskId, null);

            // 更新本地记录
            flowTask.setAssignee(null)
                    .setAssigneeName(null)
                    .setClaimTime(null)
                    .setStatus(1); // 待办理
            updateById(flowTask);

            log.info("归还任务成功: taskId={}", taskId);
        } catch (Exception e) {
            log.error("归还任务失败: taskId={}", taskId, e);
            throw new BusinessException("500", "归还任务失败: " + e.getMessage());
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void completeTask(CompleteTaskRequest request, String userId, String userName) {
        // 分布式锁防止同一任务被并发审批
        distributedLockService.executeWithLock("task:" + request.getTaskId(), () -> {
            doCompleteTask(request, userId, userName);
            return null;
        });
    }

    /**
     * 实际完成任务逻辑（已在分布式锁保护下执行）
     */
    private void doCompleteTask(CompleteTaskRequest request, String userId, String userName) {
        FlowTask flowTask = getTaskByTaskId(request.getTaskId());

        try {
            // 设置流程变量
            if (request.getVariables() != null) {
                flowableTaskService.setVariables(request.getTaskId(), request.getVariables());
            }

            // 设置审批结果变量
            flowableTaskService.setVariable(request.getTaskId(), "approved",
                    "approve".equals(request.getAction()));

            // Flowable完成任务
            flowableTaskService.complete(request.getTaskId());

            // 更新本地任务记录
            LocalDateTime endTime = LocalDateTime.now();
            flowTask.setStatus(0) // 已完成
                    .setEndTime(endTime)
                    .setComment(request.getComment());
            if (flowTask.getStartTime() != null) {
                flowTask.setDuration(java.time.Duration.between(
                        flowTask.getStartTime(), endTime).toMillis());
            }
            updateById(flowTask);

            // 保存审批记录
            FlowApproval approval = new FlowApproval()
                    .setFlowTaskId(flowTask.getId())
                    .setFlowInstanceId(flowTask.getFlowInstanceId())
                    .setTaskName(flowTask.getTaskName())
                    .setAssignee(userId)
                    .setAssigneeName(userName)
                    .setAction(request.getAction())
                    .setComment(request.getComment())
                    .setAttachment(request.getAttachment())
                    .setApprovalTime(endTime)
                    .setDuration(flowTask.getDuration());
            flowApprovalService.save(approval);

            // 同步新生成的任务
            syncNewTasks(flowTask.getFlowInstanceId(), flowTask.getTaskId());

            // 检查流程实例是否已完成
            checkAndCompleteInstance(flowTask.getFlowInstanceId());

            // 通知流程发起人审批结果
            try {
                FlowInstance instance = flowInstanceService.getById(flowTask.getFlowInstanceId());
                if (instance != null && instance.getStartUserId() != null) {
                    String instanceTitle = instance.getTitle() != null ? instance.getTitle() : "未命名流程";
                    flowNotificationService.sendApprovalResultNotification(
                            instance.getStartUserId(), instanceTitle,
                            request.getAction(), userName, request.getComment(),
                            flowTask.getFlowInstanceId(), flowTask.getTaskId());
                }
            } catch (Exception e) {
                log.warn("发送审批结果通知失败（非致命）: {}", e.getMessage());
            }

            log.info("完成任务成功: taskId={}, action={}", request.getTaskId(), request.getAction());
        } catch (Exception e) {
            log.error("完成任务失败: taskId={}", request.getTaskId(), e);
            throw new BusinessException("500", "完成任务失败: " + e.getMessage());
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void transferTask(TransferTaskRequest request, String userId, String userName) {
        FlowTask flowTask = getTaskByTaskId(request.getTaskId());

        String originalAssignee = flowTask.getAssignee();

        try {
            // Flowable转办
            flowableTaskService.setAssignee(request.getTaskId(), request.getTargetAssignee());

            try {
                // 直接更新原记录的办理人（保持同一 task_id，避免唯一约束冲突）
                flowTask.setAssignee(request.getTargetAssignee())
                        .setAssigneeName(request.getTargetAssigneeName())
                        .setClaimTime(LocalDateTime.now());
                updateById(flowTask);
            } catch (Exception e) {
                // 本地失败，回退 Flowable 转办
                try { flowableTaskService.setAssignee(request.getTaskId(), originalAssignee); } catch (Exception ce) { log.error("补偿回退 transfer 失败", ce); }
                throw e;
            }

            // 保存审批记录（转办记录）
            FlowApproval approval = new FlowApproval()
                    .setFlowTaskId(flowTask.getId())
                    .setFlowInstanceId(flowTask.getFlowInstanceId())
                    .setTaskName(flowTask.getTaskName())
                    .setAssignee(userId)
                    .setAssigneeName(userName)
                    .setAction("transfer")
                    .setComment("转办给: " + request.getTargetAssigneeName() +
                            (request.getReason() != null ? "，原因: " + request.getReason() : ""))
                    .setApprovalTime(LocalDateTime.now());
            flowApprovalService.save(approval);

            log.info("转办任务成功: taskId={}, target={}", request.getTaskId(), request.getTargetAssignee());
        } catch (Exception e) {
            log.error("转办任务失败: taskId={}", request.getTaskId(), e);
            throw new BusinessException("500", "转办任务失败: " + e.getMessage());
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delegateTask(String taskId, String targetUserId, String userId, String userName) {
        FlowTask flowTask = getTaskByTaskId(taskId);

        try {
            // Flowable委派
            flowableTaskService.delegateTask(taskId, targetUserId);

            // 保存审批记录（委派记录）
            FlowApproval approval = new FlowApproval()
                    .setFlowTaskId(flowTask.getId())
                    .setFlowInstanceId(flowTask.getFlowInstanceId())
                    .setTaskName(flowTask.getTaskName())
                    .setAssignee(userId)
                    .setAssigneeName(userName)
                    .setAction("delegate")
                    .setComment("委派给: " + targetUserId)
                    .setApprovalTime(LocalDateTime.now());
            flowApprovalService.save(approval);

            log.info("委派任务成功: taskId={}, target={}", taskId, targetUserId);
        } catch (Exception e) {
            log.error("委派任务失败: taskId={}", taskId, e);
            throw new BusinessException("500", "委派任务失败: " + e.getMessage());
        }
    }

    /**
     * 根据Flowable任务ID获取本地任务记录
     */
    private FlowTask getTaskByTaskId(String taskId) {
        LambdaQueryWrapper<FlowTask> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FlowTask::getTaskId, taskId)
                .orderByDesc(FlowTask::getId)
                .last("LIMIT 1");
        FlowTask flowTask = getOne(wrapper);
        if (flowTask == null) {
            throw new BusinessException("404", "任务不存在: " + taskId);
        }
        return flowTask;
    }

    /**
     * 同步完成后新生成的任务
     */
    private void syncNewTasks(Long flowInstanceId, String completedTaskId) {
        try {
            FlowInstance instance = flowInstanceService.getById(flowInstanceId);
            if (instance == null) return;

            List<Task> tasks = flowableTaskService.createTaskQuery()
                    .processInstanceId(instance.getProcessInstanceId())
                    .list();

            for (Task task : tasks) {
                // 检查是否已存在
                LambdaQueryWrapper<FlowTask> existWrapper = new LambdaQueryWrapper<>();
                existWrapper.eq(FlowTask::getTaskId, task.getId());
                if (count(existWrapper) == 0) {
                    FlowTask newTask = new FlowTask()
                            .setFlowInstanceId(flowInstanceId)
                            .setTaskId(task.getId())
                            .setTaskName(task.getName())
                            .setTaskKey(task.getTaskDefinitionKey())
                            .setAssignee(task.getAssignee())
                            .setStartTime(LocalDateTime.now())
                            .setStatus(task.getAssignee() != null ? 2 : 1)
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
                        newTask.setCandidateUsers(candidateUsers);
                    }
                    if (!candidateGroups.isEmpty()) {
                        newTask.setCandidateGroups(candidateGroups);
                    }

                    save(newTask);
                }
            }
        } catch (Exception e) {
            log.warn("同步新任务失败（非致命错误）: {}", e.getMessage());
        }
    }

    /**
     * 检查并更新流程实例完成状态
     */
    private void checkAndCompleteInstance(Long flowInstanceId) {
        try {
            FlowInstance instance = flowInstanceService.getById(flowInstanceId);
            if (instance == null) return;

            // 检查Flowable是否还有活跃任务
            long activeTaskCount = flowableTaskService.createTaskQuery()
                    .processInstanceId(instance.getProcessInstanceId())
                    .count();

            if (activeTaskCount == 0) {
                // 流程已完成
                LocalDateTime endTime = LocalDateTime.now();
                instance.setStatus(0) // 已完成
                        .setEndTime(endTime);
                if (instance.getStartTime() != null) {
                    instance.setDuration(java.time.Duration.between(
                            instance.getStartTime(), endTime).toMillis());
                }
                flowInstanceService.updateById(instance);
                log.info("流程实例已完成: flowInstanceId={}", flowInstanceId);
            }
        } catch (Exception e) {
            log.warn("检查流程实例完成状态失败（非致命错误）: {}", e.getMessage());
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void rejectToNode(RejectRequest request, String userId, String userName) {
        FlowTask flowTask = getTaskByTaskId(request.getTaskId());
        FlowInstance instance = flowInstanceService.getById(flowTask.getFlowInstanceId());
        if (instance == null) {
            throw new BusinessException("404", "流程实例不存在");
        }

        try {
            String processInstanceId = instance.getProcessInstanceId();

            // 获取当前活动节点ID
            String currentActivityId = flowTask.getTaskKey();

            // 确定目标节点
            String targetActivityId = request.getTargetNodeKey();
            if (targetActivityId == null || targetActivityId.isEmpty()) {
                // 未指定目标节点，驳回到开始事件后的第一个节点
                targetActivityId = "startEvent";
            }

            // 设置流程变量
            if (request.getVariables() != null) {
                flowableTaskService.setVariables(request.getTaskId(), request.getVariables());
            }
            flowableTaskService.setVariable(request.getTaskId(), "approved", false);
            flowableTaskService.setVariable(request.getTaskId(), "rejectReason", request.getReason());

            // 使用 Flowable RuntimeService 移动 Token 到目标节点
            runtimeService.createChangeActivityStateBuilder()
                    .processInstanceId(processInstanceId)
                    .moveActivityIdTo(currentActivityId, targetActivityId)
                    .changeState();

            // 更新本地任务记录
            flowTask.setStatus(0).setEndTime(LocalDateTime.now())
                    .setComment("驳回: " + request.getReason());
            updateById(flowTask);

            // 保存审批记录
            FlowApproval approval = new FlowApproval()
                    .setFlowTaskId(flowTask.getId())
                    .setFlowInstanceId(flowTask.getFlowInstanceId())
                    .setTaskName(flowTask.getTaskName())
                    .setAssignee(userId)
                    .setAssigneeName(userName)
                    .setAction("reject")
                    .setComment("驳回到节点: " + targetActivityId + "，原因: " + request.getReason())
                    .setApprovalTime(LocalDateTime.now());
            flowApprovalService.save(approval);

            // 同步新任务
            syncNewTasks(flowTask.getFlowInstanceId(), request.getTaskId());

            log.info("驳回到节点成功: taskId={}, targetNode={}", request.getTaskId(), targetActivityId);
        } catch (Exception e) {
            log.error("驳回到节点失败: taskId={}", request.getTaskId(), e);
            throw new BusinessException("500", "驳回到节点失败: " + e.getMessage());
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void addSign(AddSignRequest request, String userId, String userName) {
        FlowTask flowTask = getTaskByTaskId(request.getTaskId());

        try {
            for (int i = 0; i < request.getUserIds().size(); i++) {
                String targetUserId = request.getUserIds().get(i);
                String targetUserName = (request.getUserNames() != null && i < request.getUserNames().size())
                        ? request.getUserNames().get(i) : targetUserId;

                switch (request.getSignType()) {
                    case "parallel":
                        // 并行加签：为每个加签人创建候选任务
                        flowableTaskService.addCandidateUser(request.getTaskId(), targetUserId);
                        break;
                    case "before":
                    case "after":
                    default:
                        // 前加签/后加签：添加候选人（Flowable中通过候选人实现顺序审批）
                        flowableTaskService.addCandidateUser(request.getTaskId(), targetUserId);
                        break;
                }

                // 更新本地任务的候选用户
                String existingCandidates = flowTask.getCandidateUsers();
                String newCandidates = (existingCandidates != null ? existingCandidates + "," : "") + targetUserId;
                flowTask.setCandidateUsers(newCandidates);
            }
            updateById(flowTask);

            // 保存审批记录
            FlowApproval approval = new FlowApproval()
                    .setFlowTaskId(flowTask.getId())
                    .setFlowInstanceId(flowTask.getFlowInstanceId())
                    .setTaskName(flowTask.getTaskName())
                    .setAssignee(userId)
                    .setAssigneeName(userName)
                    .setAction("addSign")
                    .setComment(String.format("加签(%s): %s", request.getSignType(),
                            String.join(",", request.getUserIds())))
                    .setApprovalTime(LocalDateTime.now());
            flowApprovalService.save(approval);

            log.info("加签成功: taskId={}, signtype={}, users={}", request.getTaskId(),
                    request.getSignType(), request.getUserIds());
        } catch (Exception e) {
            log.error("加签失败: taskId={}", request.getTaskId(), e);
            throw new BusinessException("500", "加签失败: " + e.getMessage());
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void ccToUsers(String taskId, String userIds, String senderName) {
        FlowTask flowTask = getTaskByTaskId(taskId);
        FlowInstance instance = flowInstanceService.getById(flowTask.getFlowInstanceId());

        String instanceTitle = (instance != null && instance.getTitle() != null)
                ? instance.getTitle() : "未命名流程";

        flowNotificationService.sendCcNotification(
                userIds, flowTask.getTaskName(), instanceTitle, senderName,
                flowTask.getFlowInstanceId(), flowTask.getTaskId());

        log.info("抄送成功: taskId={}, userIds={}", taskId, userIds);
    }

    @Override
    public BatchOperationResult batchCompleteTask(BatchCompleteTaskRequest request, String userId, String userName) {
        List<String> taskIds = request.getTaskIds();
        BatchOperationResult result = BatchOperationResult.init(taskIds.size());

        log.info("开始批量完成任务: userId={}, action={}, totalTasks={}", 
                userId, request.getAction(), taskIds.size());

        for (String taskId : taskIds) {
            try {
                // 根据操作类型执行不同逻辑
                switch (request.getAction()) {
                    case "approve":
                    case "reject":
                        completeSingleTask(taskId, request, userId, userName);
                        result.addSuccess(taskId);
                        break;
                    case "transfer":
                        transferSingleTask(taskId, request, userId, userName);
                        result.addSuccess(taskId);
                        break;
                    default:
                        result.addFail(taskId, "不支持的操作类型: " + request.getAction());
                        break;
                }
            } catch (Exception e) {
                log.error("批量任务处理失败: taskId={}", taskId, e);
                result.addFail(taskId, e.getMessage());
            }
        }

        log.info("批量完成任务结束: success={}, fail={}", 
                result.getSuccessCount(), result.getFailCount());

        return result;
    }

    /**
     * 完成单个任务（内部方法）
     */
    private void completeSingleTask(String taskId, BatchCompleteTaskRequest request, 
                                    String userId, String userName) {
        // 构建 CompleteTaskRequest
        CompleteTaskRequest completeRequest = new CompleteTaskRequest();
        completeRequest.setTaskId(taskId);
        completeRequest.setAction(request.getAction());
        
        // 优先使用独立意见，否则使用统一意见
        if (request.getTaskComments() != null && request.getTaskComments().containsKey(taskId)) {
            completeRequest.setComment(request.getTaskComments().get(taskId));
        } else {
            completeRequest.setComment(request.getComment());
        }
        
        completeRequest.setVariables(request.getVariables());

        // 调用现有的完成任务逻辑
        completeTask(completeRequest, userId, userName);
    }

    /**
     * 转办单个任务（内部方法）
     */
    private void transferSingleTask(String taskId, BatchCompleteTaskRequest request,
                                    String userId, String userName) {
        if (request.getTargetAssignee() == null || request.getTargetAssignee().isEmpty()) {
            throw new BusinessException("400", "转办时必须指定目标办理人");
        }

        // 构建 TransferTaskRequest
        TransferTaskRequest transferRequest = new TransferTaskRequest();
        transferRequest.setTaskId(taskId);
        transferRequest.setTargetAssignee(request.getTargetAssignee());
        transferRequest.setTargetAssigneeName(request.getTargetAssigneeName());
        transferRequest.setReason(request.getComment());

        // 调用现有的转办逻辑
        transferTask(transferRequest, userId, userName);
    }
}