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
import com.cqcnihao.bigx.flow.service.FlowCandidateGroupMemberService;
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
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 流程任务服务实现
 * <p>
 * TODO(Q1)：本类职责偏重（审批/转办/加签/批量/通知混杂，750+ 行），建议后续按领域拆分为
 * 独立的审批、转办、批量等 Service；当前仅做了安全的局部抽取（审批记录构建、通知发送），
 * 未改变任何对外接口与行为。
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

    @Autowired
    @Lazy
    private FlowCandidateGroupMemberService candidateGroupMemberService;

    /** P1-7：以编程式事务替代方法级 @Transactional，使分布式锁在事务开启前获取，缩小锁边界 */
    @Autowired
    private TransactionTemplate transactionTemplate;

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
    public IPage<FlowTask> pagePendingTasks(int current, int size, String assignee) {
        size = Math.min(size, MAX_PAGE_SIZE);
        LambdaQueryWrapper<FlowTask> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FlowTask::getAssignee, assignee)
                .in(FlowTask::getStatus, 1, 2) // 待办理、已拾取
                .orderByAsc(FlowTask::getCreateTime);
        return page(new Page<>(current, size), wrapper);
    }

    @Override
    public IPage<FlowTask> pageCompletedTasks(int current, int size, String assignee) {
        size = Math.min(size, MAX_PAGE_SIZE);
        LambdaQueryWrapper<FlowTask> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FlowTask::getAssignee, assignee)
                .eq(FlowTask::getStatus, 0) // 已完成
                .orderByDesc(FlowTask::getEndTime);
        return page(new Page<>(current, size), wrapper);
    }

    @Override
    public List<FlowTask> claimableTasks(String userId) {
        List<String> groupCodes = candidateGroupMemberService.listGroupCodesByUserId(userId);
        return list(buildClaimableWrapper(userId, groupCodes));
    }

    @Override
    public IPage<FlowTask> pageClaimableTasks(int current, int size, String userId) {
        size = Math.min(size, MAX_PAGE_SIZE);
        List<String> groupCodes = candidateGroupMemberService.listGroupCodesByUserId(userId);
        return page(new Page<>(current, size), buildClaimableWrapper(userId, groupCodes));
    }

    /**
     * 构建「可拾取任务」查询条件。
     * <p>
     * P1-4：候选用户/候选组为 CSV 逗号分隔存储，原 like '%x%' 写法无法走索引，
     * 且可能误匹配子串（如组编码 "grp1" 命中 "grp12"）。改为 FIND_IN_SET 精确匹配
     * CSV 元素，语义等价且更严格；若后续拆出候选关联表并建冗余索引可进一步优化，
     * 当前为最小侵入改法。{0} 为 MP 预编译占位符，无注入风险。
     */
    private LambdaQueryWrapper<FlowTask> buildClaimableWrapper(String userId, List<String> groupCodes) {
        LambdaQueryWrapper<FlowTask> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FlowTask::getStatus, 1)
                .and(w -> {
                    w.apply("FIND_IN_SET({0}, candidate_users)", userId);
                    if (!groupCodes.isEmpty()) {
                        for (String code : groupCodes) {
                            w.or().apply("FIND_IN_SET({0}, candidate_groups)", code);
                        }
                    }
                })
                .orderByAsc(FlowTask::getCreateTime);
        return wrapper;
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
            // S11：内部异常细节只进日志，客户端返回固定业务文案
            throw new BusinessException("500", "拾取任务失败，请稍后重试");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void unclaimTask(String taskId, String userId) {
        FlowTask flowTask = getTaskByTaskId(taskId);

        // 校验当前用户是否为该任务的办理人，防止越权归还他人任务
        if (flowTask.getAssignee() != null
                && !String.valueOf(flowTask.getAssignee()).equals(userId)) {
            // Q3：修复遗留占位符，恢复正常业务文案
            throw new BusinessException("403", "无权操作该任务，仅办理人可归还任务");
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
            // S11：内部异常细节只进日志，客户端返回固定业务文案
            throw new BusinessException("500", "归还任务失败，请稍后重试");
        }
    }

    @Override
    public void completeTask(CompleteTaskRequest request, String userId, String userName) {
        completeTask(request, userId, userName, true);
    }

    /**
     * 完成任务。
     * <p>
     * P1-7：移除方法级 @Transactional，改为在分布式锁内用 TransactionTemplate 开启事务，
     * 锁在事务开启前获取、事务提交后释放，缩小分布式锁覆盖的事务范围（锁不再包裹整个事务）。
     *
     * @param notifyStarter 是否发送审批结果通知（批量审批场景下由外层合并发送）
     */
    private void completeTask(CompleteTaskRequest request, String userId, String userName, boolean notifyStarter) {
        // 分布式锁防止同一任务被并发审批（事务在锁内开启，提交后才释放锁）
        distributedLockService.executeWithLock("task:" + request.getTaskId(), () -> {
            transactionTemplate.executeWithoutResult(status ->
                    doCompleteTask(request, userId, userName, notifyStarter));
            return null;
        });
    }

    /**
     * 实际完成任务逻辑（已在分布式锁保护、事务上下文中执行）
     */
    private void doCompleteTask(CompleteTaskRequest request, String userId, String userName, boolean notifyStarter) {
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

            // 保存审批记录（Q1：公共字段抽取）
            FlowApproval approval = buildApproval(flowTask, userId, userName,
                    request.getAction(), request.getComment(), endTime)
                    .setAttachment(request.getAttachment())
                    .setDuration(flowTask.getDuration());
            flowApprovalService.save(approval);

            // 同步新生成的任务
            syncNewTasks(flowTask.getFlowInstanceId(), flowTask.getTaskId());

            // 检查流程实例是否已完成
            checkAndCompleteInstance(flowTask.getFlowInstanceId());

            // 通知流程发起人审批结果（P1-7：外部通知移到事务提交后发送）
            if (notifyStarter) {
                sendApprovalResultAfterCommit(flowTask.getFlowInstanceId(), flowTask.getTaskId(),
                        request.getAction(), userName, request.getComment());
            }

            log.info("完成任务成功: taskId={}, action={}", request.getTaskId(), request.getAction());
        } catch (Exception e) {
            log.error("完成任务失败: taskId={}", request.getTaskId(), e);
            // S11：内部异常细节只进日志，客户端返回固定业务文案
            throw new BusinessException("500", "完成任务失败，请稍后重试");
        }
    }

    /**
     * 事务提交后发送审批结果通知（P1-7：外部 HTTP 调用移出事务，缩短事务持锁时间）。
     * 无事务上下文时兜底直接发送，保持原有行为。
     */
    private void sendApprovalResultAfterCommit(Long flowInstanceId, String taskId,
                                               String action, String userName, String comment) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            sendApprovalResultNotification(flowInstanceId, taskId, action, userName, comment);
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                sendApprovalResultNotification(flowInstanceId, taskId, action, userName, comment);
            }
        });
    }

    /**
     * 发送审批结果通知（发送失败仅记录日志，不影响主流程）
     */
    private void sendApprovalResultNotification(Long flowInstanceId, String taskId,
                                                String action, String userName, String comment) {
        try {
            FlowInstance instance = flowInstanceService.getById(flowInstanceId);
            if (instance != null && instance.getStartUserId() != null) {
                String instanceTitle = instance.getTitle() != null ? instance.getTitle() : "未命名流程";
                flowNotificationService.sendApprovalResultNotification(
                        instance.getStartUserId(), instanceTitle,
                        action, userName, comment, flowInstanceId, taskId);
            }
        } catch (Exception e) {
            log.warn("发送审批结果通知失败（非致命）: {}", e.getMessage());
        }
    }

    /**
     * 构建审批记录公共字段（Q1：内聚抽取，减少各操作间的重复代码）
     */
    private FlowApproval buildApproval(FlowTask flowTask, String userId, String userName,
                                       String action, String comment, LocalDateTime approvalTime) {
        return new FlowApproval()
                .setFlowTaskId(flowTask.getId())
                .setFlowInstanceId(flowTask.getFlowInstanceId())
                .setTaskName(flowTask.getTaskName())
                .setAssignee(userId)
                .setAssigneeName(userName)
                .setAction(action)
                .setComment(comment)
                .setApprovalTime(approvalTime);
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

            // 保存审批记录（转办记录）（Q1：公共字段抽取）
            FlowApproval approval = buildApproval(flowTask, userId, userName, "transfer",
                    "转办给: " + request.getTargetAssigneeName() +
                            (request.getReason() != null ? "，原因: " + request.getReason() : ""),
                    LocalDateTime.now());
            flowApprovalService.save(approval);

            log.info("转办任务成功: taskId={}, target={}", request.getTaskId(), request.getTargetAssignee());
        } catch (Exception e) {
            log.error("转办任务失败: taskId={}", request.getTaskId(), e);
            // S11：内部异常细节只进日志，客户端返回固定业务文案
            throw new BusinessException("500", "转办任务失败，请稍后重试");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delegateTask(String taskId, String targetUserId, String userId, String userName) {
        FlowTask flowTask = getTaskByTaskId(taskId);

        try {
            // Flowable委派
            flowableTaskService.delegateTask(taskId, targetUserId);

            // 保存审批记录（委派记录）（Q1：公共字段抽取）
            FlowApproval approval = buildApproval(flowTask, userId, userName, "delegate",
                    "委派给: " + targetUserId, LocalDateTime.now());
            flowApprovalService.save(approval);

            log.info("委派任务成功: taskId={}, target={}", taskId, targetUserId);
        } catch (Exception e) {
            log.error("委派任务失败: taskId={}", taskId, e);
            // S11：内部异常细节只进日志，客户端返回固定业务文案
            throw new BusinessException("500", "委派任务失败，请稍后重试");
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

            // P1-2：一次 in 查询已存在的 taskId 集合，内存求差，避免循环逐条 count
            List<String> flowableTaskIds = tasks.stream().map(Task::getId).collect(Collectors.toList());
            Set<String> existingTaskIds = flowableTaskIds.isEmpty()
                    ? Collections.emptySet()
                    : list(new LambdaQueryWrapper<FlowTask>()
                            .select(FlowTask::getTaskId)
                            .in(FlowTask::getTaskId, flowableTaskIds))
                            .stream()
                            .map(FlowTask::getTaskId)
                            .collect(Collectors.toSet());

            for (Task task : tasks) {
                // 内存判断是否已存在
                if (!existingTaskIds.contains(task.getId())) {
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

            // 保存审批记录（Q1：公共字段抽取）
            FlowApproval approval = buildApproval(flowTask, userId, userName, "reject",
                    "驳回到节点: " + targetActivityId + "，原因: " + request.getReason(),
                    LocalDateTime.now());
            flowApprovalService.save(approval);

            // 同步新任务
            syncNewTasks(flowTask.getFlowInstanceId(), request.getTaskId());

            log.info("驳回到节点成功: taskId={}, targetNode={}", request.getTaskId(), targetActivityId);
        } catch (Exception e) {
            log.error("驳回到节点失败: taskId={}", request.getTaskId(), e);
            // S11：内部异常细节只进日志，客户端返回固定业务文案
            throw new BusinessException("500", "驳回到节点失败，请稍后重试");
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

            // 保存审批记录（Q1：公共字段抽取）
            FlowApproval approval = buildApproval(flowTask, userId, userName, "addSign",
                    String.format("加签(%s): %s", request.getSignType(),
                            String.join(",", request.getUserIds())),
                    LocalDateTime.now());
            flowApprovalService.save(approval);

            log.info("加签成功: taskId={}, signtype={}, users={}", request.getTaskId(),
                    request.getSignType(), request.getUserIds());
        } catch (Exception e) {
            log.error("加签失败: taskId={}", request.getTaskId(), e);
            // S11：内部异常细节只进日志，客户端返回固定业务文案
            throw new BusinessException("500", "加签失败，请稍后重试");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void ccToUsers(String taskId, String userIds, String senderName) {
        FlowTask flowTask = getTaskByTaskId(taskId);
        FlowInstance instance = flowInstanceService.getById(flowTask.getFlowInstanceId());

        String instanceTitle = (instance != null && instance.getTitle() != null)
                ? instance.getTitle() : "未命名流程";

        // P1-7：抄送通知为外部调用，移到事务提交后发送，避免外部 HTTP 拖长事务
        Long flowInstanceId = flowTask.getFlowInstanceId();
        String flowableTaskId = flowTask.getTaskId();
        String taskName = flowTask.getTaskName();
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    try {
                        flowNotificationService.sendCcNotification(
                                userIds, taskName, instanceTitle, senderName,
                                flowInstanceId, flowableTaskId);
                    } catch (Exception e) {
                        log.warn("发送抄送通知失败（非致命）: {}", e.getMessage());
                    }
                }
            });
        } else {
            // 无事务上下文时兜底直接发送
            flowNotificationService.sendCcNotification(
                    userIds, taskName, instanceTitle, senderName,
                    flowInstanceId, flowableTaskId);
        }

        log.info("抄送成功: taskId={}, userIds={}", taskId, userIds);
    }

    @Override
    public BatchOperationResult batchCompleteTask(BatchCompleteTaskRequest request, String userId, String userName) {
        List<String> taskIds = request.getTaskIds();
        BatchOperationResult result = BatchOperationResult.init(taskIds.size());

        log.info("开始批量完成任务: userId={}, action={}, totalTasks={}",
                userId, request.getAction(), taskIds.size());

        List<String> successTaskIds = new ArrayList<>();
        for (String taskId : taskIds) {
            try {
                // 根据操作类型执行不同逻辑
                switch (request.getAction()) {
                    case "approve":
                    case "reject":
                        // P1-3：批量完成场景下跳过单任务通知，循环结束后按实例合并发送
                        completeSingleTask(taskId, request, userId, userName);
                        result.addSuccess(taskId);
                        successTaskIds.add(taskId);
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

        // P1-3：按流程实例合并发送审批结果通知（共享批量查询，同一实例只发一次）
        if ("approve".equals(request.getAction()) || "reject".equals(request.getAction())) {
            sendMergedApprovalNotifications(successTaskIds, request, userName);
        }

        log.info("批量完成任务结束: success={}, fail={}",
                result.getSuccessCount(), result.getFailCount());

        return result;
    }

    /**
     * 批量审批完成后按流程实例合并发送审批结果通知（P1-3）。
     * <p>
     * 一次 in 查询本地任务收集实例ID，一次 listByIds 批量查询流程实例，
     * 同一实例的多个任务只发送一条合并通知，消除循环内重复查询与重复通知。
     * 发送失败仅记录日志，不影响批量结果。
     */
    private void sendMergedApprovalNotifications(List<String> successTaskIds,
                                                 BatchCompleteTaskRequest request, String userName) {
        if (successTaskIds.isEmpty()) {
            return;
        }
        try {
            // 一次查询本地任务，按流程实例分组
            List<FlowTask> tasks = list(new LambdaQueryWrapper<FlowTask>()
                    .in(FlowTask::getTaskId, successTaskIds));
            Map<Long, List<String>> instanceTaskIds = tasks.stream()
                    .collect(Collectors.groupingBy(FlowTask::getFlowInstanceId,
                            Collectors.mapping(FlowTask::getTaskId, Collectors.toList())));
            if (instanceTaskIds.isEmpty()) {
                return;
            }

            // 一次批量查询流程实例（共享实例查询）
            Map<Long, FlowInstance> instanceMap = flowInstanceService
                    .listByIds(instanceTaskIds.keySet()).stream()
                    .collect(Collectors.toMap(FlowInstance::getId, i -> i));

            for (Map.Entry<Long, List<String>> entry : instanceTaskIds.entrySet()) {
                FlowInstance instance = instanceMap.get(entry.getKey());
                if (instance == null || instance.getStartUserId() == null) {
                    continue;
                }
                // 合并批内各任务的审批意见（独立意见优先，否则使用统一意见）
                String mergedComment = entry.getValue().stream()
                        .map(tid -> (request.getTaskComments() != null && request.getTaskComments().containsKey(tid))
                                ? request.getTaskComments().get(tid) : request.getComment())
                        .filter(c -> c != null && !c.isBlank())
                        .collect(Collectors.joining("；"));
                String instanceTitle = instance.getTitle() != null ? instance.getTitle() : "未命名流程";
                flowNotificationService.sendApprovalResultNotification(
                        instance.getStartUserId(), instanceTitle,
                        request.getAction(), userName, mergedComment,
                        instance.getId(), String.join(",", entry.getValue()));
            }
        } catch (Exception e) {
            log.warn("批量审批结果通知发送失败（非致命）: {}", e.getMessage());
        }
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

        // 调用现有的完成任务逻辑（跳过单任务通知，由外层合并发送）
        completeTask(completeRequest, userId, userName, false);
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