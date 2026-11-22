package com.cqcnihao.bigx.flow.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.cqcnihao.bigx.flow.entity.FlowTask;
import com.cqcnihao.bigx.flow.service.FlowNotificationService;
import com.cqcnihao.bigx.flow.service.FlowTaskService;
import com.cqcnihao.bigx.flow.service.FlowTimeoutReminderService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 流程超时提醒服务实现
 * 
 * @author bigweb
 */
@Slf4j
@Service
public class FlowTimeoutReminderServiceImpl implements FlowTimeoutReminderService {

    @Autowired
    private FlowTaskService flowTaskService;

    @Autowired
    private FlowNotificationService flowNotificationService;

    /** 审批超时时间（小时），默认24小时 */
    @Value("${flow.approval.timeout-hours:24}")
    private int timeoutHours;

    /** 是否启用审批提醒 */
    @Value("${flow.approval.reminder-enabled:true}")
    private boolean reminderEnabled;

    /**
     * 定时扫描超时任务（每小时执行一次）
     */
    @Scheduled(cron = "0 0 * * * ?")
    public void scheduledScan() {
        if (!reminderEnabled) {
            return;
        }
        log.info("开始定时扫描超时任务...");
        Map<String, Object> result = scanAndRemind();
        log.info("定时扫描超时任务完成: {}", result);
    }

    @Override
    public Map<String, Object> scanAndRemind() {
        Map<String, Object> result = new LinkedHashMap<>();

        List<FlowTask> timeoutTasks = getTimeoutTasks();
        List<FlowTask> upcomingTimeoutTasks = getUpcomingTimeoutTasks(4); // 4小时内即将超时

        int remindedCount = 0;

        // 发送超时提醒
        for (FlowTask task : timeoutTasks) {
            try {
                sendReminder(task, true);
                remindedCount++;
            } catch (Exception e) {
                log.error("发送超时提醒失败: taskId={}", task.getTaskId(), e);
            }
        }

        // 发送即将超时提醒
        for (FlowTask task : upcomingTimeoutTasks) {
            try {
                sendReminder(task, false);
                remindedCount++;
            } catch (Exception e) {
                log.error("发送即将超时提醒失败: taskId={}", task.getTaskId(), e);
            }
        }

        result.put("timeoutCount", timeoutTasks.size());
        result.put("upcomingTimeoutCount", upcomingTimeoutTasks.size());
        result.put("remindedCount", remindedCount);
        result.put("scanTime", LocalDateTime.now().toString());

        return result;
    }

    @Override
    public List<FlowTask> getTimeoutTasks() {
        LocalDateTime cutoffTime = LocalDateTime.now().minusHours(timeoutHours);

        LambdaQueryWrapper<FlowTask> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(FlowTask::getStatus, 1, 2) // 待办理、已拾取
                .lt(FlowTask::getCreateTime, cutoffTime)
                .orderByAsc(FlowTask::getCreateTime);

        return flowTaskService.list(wrapper);
    }

    @Override
    public List<FlowTask> getUpcomingTimeoutTasks(int withinHours) {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime warningTime = now.minusHours(timeoutHours - withinHours);
        LocalDateTime cutoffTime = now.minusHours(timeoutHours);

        LambdaQueryWrapper<FlowTask> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(FlowTask::getStatus, 1, 2)
                .ge(FlowTask::getCreateTime, cutoffTime)
                .lt(FlowTask::getCreateTime, warningTime)
                .orderByAsc(FlowTask::getCreateTime);

        return flowTaskService.list(wrapper);
    }

    /**
     * 发送提醒通知
     * 
     * @param task 任务
     * @param isTimeout 是否已超时
     */
    private void sendReminder(FlowTask task, boolean isTimeout) {
        String assignee = task.getAssignee();
        if (assignee == null || assignee.isEmpty()) {
            log.warn("任务无办理人，跳过提醒: taskId={}", task.getTaskId());
            return;
        }

        java.time.Duration elapsed = java.time.Duration.between(task.getCreateTime(), LocalDateTime.now());
        long elapsedHours = elapsed.toHours();

        flowNotificationService.sendTimeoutReminder(
                assignee, task.getTaskName(), elapsedHours, isTimeout,
                task.getFlowInstanceId(), task.getTaskId());
    }
}
