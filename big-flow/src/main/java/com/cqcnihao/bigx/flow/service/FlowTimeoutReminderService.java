package com.cqcnihao.bigx.flow.service;

import com.cqcnihao.bigx.flow.entity.FlowTask;

import java.util.List;
import java.util.Map;

/**
 * 流程超时提醒服务接口
 * 
 * @author bigweb
 */
public interface FlowTimeoutReminderService {

    /**
     * 扫描超时任务并发送提醒
     * 
     * @return 提醒结果
     */
    Map<String, Object> scanAndRemind();

    /**
     * 获取超时任务列表
     * 
     * @return 超时任务列表
     */
    List<FlowTask> getTimeoutTasks();

    /**
     * 获取即将超时任务列表（在超时阈值内）
     * 
     * @param withinHours 在多少小时内即将超时
     * @return 即将超时任务列表
     */
    List<FlowTask> getUpcomingTimeoutTasks(int withinHours);
}
