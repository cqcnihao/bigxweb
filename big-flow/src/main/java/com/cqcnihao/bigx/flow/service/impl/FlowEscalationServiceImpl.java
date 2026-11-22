package com.cqcnihao.bigx.flow.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.repository.AbstractRepository;
import com.cqcnihao.bigx.core.exception.BusinessException;
import com.cqcnihao.bigx.flow.entity.FlowEscalation;
import com.cqcnihao.bigx.flow.entity.FlowEscalationLog;
import com.cqcnihao.bigx.flow.entity.FlowTask;
import com.cqcnihao.bigx.flow.mapper.FlowEscalationLogMapper;
import com.cqcnihao.bigx.flow.mapper.FlowEscalationMapper;
import com.cqcnihao.bigx.flow.mapper.FlowTaskMapper;
import com.cqcnihao.bigx.flow.service.FlowEscalationService;
import com.cqcnihao.bigx.flow.service.FlowNotificationService;
import lombok.extern.slf4j.Slf4j;
import org.flowable.engine.TaskService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 自动升级服务实现
 * <p>
 * 核心逻辑：查询超时未完成的任务，根据升级规则自动转办并发送通知。
 * 
 * @author bigweb
 */
@Slf4j
@Service
@Primary
public class FlowEscalationServiceImpl extends AbstractRepository<FlowEscalationMapper, FlowEscalation> implements FlowEscalationService {
    private final FlowEscalationMapper baseMapper;

    public FlowEscalationServiceImpl(FlowEscalationMapper baseMapper) {
        this.baseMapper = baseMapper;
    }

    @Override
    public FlowEscalationMapper getBaseMapper() {
        return baseMapper;
    }

    @Override
    public boolean saveBatch(java.util.Collection<FlowEscalation> entityList, int batchSize) {
        entityList.forEach(this::save);
        return true;
    }

    @Override
    public boolean saveOrUpdateBatch(java.util.Collection<FlowEscalation> entityList, int batchSize) {
        entityList.forEach(this::saveOrUpdate);
        return true;
    }

    @Override
    public boolean updateBatchById(java.util.Collection<FlowEscalation> entityList, int batchSize) {
        entityList.forEach(this::updateById);
        return true;
    }

    @Autowired
    private FlowTaskMapper flowTaskMapper;

    @Autowired
    private FlowEscalationLogMapper escalationLogMapper;

    @Autowired
    private TaskService flowableTaskService;

    @Autowired
    private FlowNotificationService notificationService;

    @Override
    public IPage<FlowEscalation> page(int pageNum, int pageSize, String keyword, Integer status) {
        Page<FlowEscalation> page = new Page<>(pageNum, pageSize);
        LambdaQueryWrapper<FlowEscalation> wrapper = new LambdaQueryWrapper<>();

        if (keyword != null && !keyword.isEmpty()) {
            wrapper.like(FlowEscalation::getRuleName, keyword);
        }

        if (status != null) {
            wrapper.eq(FlowEscalation::getStatus, status);
        }

        wrapper.orderByAsc(FlowEscalation::getPriority)
               .orderByDesc(FlowEscalation::getCreateTime);
        
        return page(page, wrapper);
    }

    @Override
    public FlowEscalation getById(Long id) {
        FlowEscalation escalation = baseMapper.selectById(id);
        if (escalation == null) {
            throw new BusinessException("404", "升级规则不存在: " + id);
        }
        return escalation;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(FlowEscalation escalation, Long userId, String userName) {
        escalation.setCreateBy(userId);
        escalation.setCreateByName(userName);
        escalation.setStatus(escalation.getStatus() != null ? escalation.getStatus() : 1);
        
        save(escalation);
        log.info("创建升级规则成功: id={}, ruleName={}", escalation.getId(), escalation.getRuleName());
        return escalation.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(FlowEscalation escalation) {
        FlowEscalation existing = getById(escalation.getId());
        escalation.setCreateBy(existing.getCreateBy());
        escalation.setCreateByName(existing.getCreateByName());
        escalation.setCreateTime(existing.getCreateTime());
        
        updateById(escalation);
        log.info("更新升级规则成功: id={}", escalation.getId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        FlowEscalation escalation = getById(id);
        removeById(id);
        log.info("删除升级规则成功: id={}, ruleName={}", id, escalation.getRuleName());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void toggleStatus(Long id, Integer status) {
        FlowEscalation escalation = getById(id);
        escalation.setStatus(status);
        updateById(escalation);
        log.info("切换升级规则状态成功: id={}, status={}", id, status);
    }

    @Override
    public void checkAndExecuteEscalation() {
        log.info("开始执行升级检查...");

        // 查询所有启用的升级规则
        LambdaQueryWrapper<FlowEscalation> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FlowEscalation::getStatus, 1);
        List<FlowEscalation> escalations = list(wrapper);

        if (escalations.isEmpty()) {
            log.info("没有启用的升级规则，跳过检查");
            return;
        }

        int escalatedCount = 0;
        for (FlowEscalation escalation : escalations) {
            try {
                escalatedCount += processEscalationRule(escalation);
            } catch (Exception e) {
                log.error("升级检查失败: ruleName={}", escalation.getRuleName(), e);
            }
        }

        log.info("升级检查完成: 检查规则数={}, 升级任务数={}", escalations.size(), escalatedCount);
    }

    /**
     * 处理单条升级规则：查询超时任务 → 转办 → 发通知 → 记录日志
     */
    private int processEscalationRule(FlowEscalation escalation) {
        int timeoutMinutes = escalation.getTimeoutMinutes() != null ? escalation.getTimeoutMinutes() : 60;
        LocalDateTime cutoffTime = LocalDateTime.now().minusMinutes(timeoutMinutes);

        // 1. 查询超时的未完成任务（状态：1-待办理, 2-已拾取）
        LambdaQueryWrapper<FlowTask> taskWrapper = new LambdaQueryWrapper<>();
        taskWrapper.in(FlowTask::getStatus, 1, 2)
                .lt(FlowTask::getCreateTime, cutoffTime);
        List<FlowTask> timeoutTasks = flowTaskMapper.selectList(taskWrapper);

        if (timeoutTasks.isEmpty()) {
            log.debug("升级规则 '{}' 无超时任务", escalation.getRuleName());
            return 0;
        }

        int count = 0;
        for (FlowTask task : timeoutTasks) {
            try {
                FlowEscalationLog logEntry = new FlowEscalationLog();
                logEntry.setEscalationId(escalation.getId());
                logEntry.setTaskId(task.getTaskId());
                logEntry.setFlowInstanceId(task.getFlowInstanceId());
                logEntry.setOriginalAssignee(task.getAssignee());
                logEntry.setTargetUserId(escalation.getTargetUserId());
                logEntry.setEscalationLevel(escalation.getEscalationLevel());
                logEntry.setTriggerTime(LocalDateTime.now());

                long elapsedMinutes = java.time.Duration.between(task.getCreateTime(), LocalDateTime.now()).toMinutes();
                logEntry.setTriggerReason(String.format("超时%d分钟未处理（规则阈值：%d分钟）", elapsedMinutes, timeoutMinutes));

                // 2. 自动转办（如果规则启用）
                if (escalation.getAutoTransfer() != null && escalation.getAutoTransfer() == 1
                        && escalation.getTargetUserId() != null) {
                    try {
                        flowableTaskService.setAssignee(task.getTaskId(), escalation.getTargetUserId());
                        log.info("任务自动转办成功: taskId={}, from={}, to={}",
                                task.getTaskId(), task.getAssignee(), escalation.getTargetUserId());

                        // 同步更新本地任务表的办理人
                        FlowTask updateTask = new FlowTask();
                        updateTask.setId(task.getId());
                        updateTask.setAssignee(escalation.getTargetUserId());
                        flowTaskMapper.updateById(updateTask);

                        logEntry.setStatus("success");
                        logEntry.setNotificationStatus("pending");
                    } catch (Exception e) {
                        log.error("任务自动转办失败: taskId={}", task.getTaskId(), e);
                        logEntry.setStatus("failed");
                        logEntry.setErrorMessage(e.getMessage());
                    }
                } else {
                    // 仅通知，不转办
                    logEntry.setStatus("success");
                    logEntry.setNotificationStatus("pending");
                }

                // 3. 发送通知给相关人员
                if (escalation.getTargetUserId() != null) {
                    try {
                        String title = "【升级通知】" + escalation.getRuleName();
                        String content = String.format("任务 '%s' 已超时%d分钟，已升级到您的待办中。",
                                task.getTaskName(), elapsedMinutes);
                        notificationService.sendNotification(escalation.getTargetUserId(), title, content);
                        logEntry.setNotificationStatus("sent");
                    } catch (Exception e) {
                        log.warn("升级通知发送失败: taskId={}, targetUser={}",
                                task.getTaskId(), escalation.getTargetUserId(), e);
                        logEntry.setNotificationStatus("failed");
                    }
                }

                // 通知原办理人
                if (task.getAssignee() != null) {
                    try {
                        String title = "【任务升级提醒】" + task.getTaskName();
                        String content = String.format("您的任务已超时%d分钟，已自动升级到 %s。",
                                elapsedMinutes, escalation.getTargetRole() != null ? escalation.getTargetRole() : "上级");
                        notificationService.sendNotification(task.getAssignee(), title, content);
                    } catch (Exception e) {
                        log.warn("原办理人通知发送失败: taskId={}", task.getTaskId(), e);
                    }
                }

                // 4. 记录升级日志
                escalationLogMapper.insert(logEntry);
                count++;

            } catch (Exception e) {
                log.error("处理超时任务失败: taskId={}", task.getTaskId(), e);
            }
        }
        return count;
    }
}