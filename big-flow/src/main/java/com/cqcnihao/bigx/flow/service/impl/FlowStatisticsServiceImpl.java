package com.cqcnihao.bigx.flow.service.impl;

import com.cqcnihao.bigx.flow.mapper.FlowStatisticsMapper;
import com.cqcnihao.bigx.flow.service.FlowStatisticsService;
import com.cqcnihao.bigx.flow.service.FlowTimeoutReminderService;
import com.cqcnihao.bigx.flow.vo.FlowStatisticsVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 流程统计服务实现（使用自定义 SQL 替代内存加载全表统计）
 *
 * @author bigweb
 */
@Slf4j
@Service
public class FlowStatisticsServiceImpl implements FlowStatisticsService {

    @Autowired
    private FlowStatisticsMapper statisticsMapper;

    @Autowired
    private FlowTimeoutReminderService flowTimeoutReminderService;

    @Override
    public FlowStatisticsVO getDashboardOverview() {
        FlowStatisticsVO vo = statisticsMapper.dashboardOverview();
        if (vo == null) {
            vo = new FlowStatisticsVO();
        }
        // 平均流程耗时
        try {
            vo.setAvgProcessDuration(statisticsMapper.avgProcessDuration());
        } catch (Exception e) {
            log.warn("计算平均流程耗时失败: {}", e.getMessage());
        }
        // 平均任务耗时
        try {
            vo.setAvgTaskDuration(statisticsMapper.avgTaskDuration());
        } catch (Exception e) {
            log.warn("计算平均任务耗时失败: {}", e.getMessage());
        }
        // 超时任务数
        try {
            long timeoutCount = flowTimeoutReminderService.getTimeoutTasks().size();
            vo.setTimeoutTasks(timeoutCount);
        } catch (Exception e) {
            log.warn("计算超时任务数失败: {}", e.getMessage());
            vo.setTimeoutTasks(0L);
        }
        return vo;
    }

    @Override
    public FlowStatisticsVO getCategoryStats() {
        FlowStatisticsVO vo = new FlowStatisticsVO();
        vo.setCategoryStats(statisticsMapper.countByCategory());
        return vo;
    }

    @Override
    public FlowStatisticsVO getDailyTrends(int days) {
        FlowStatisticsVO vo = new FlowStatisticsVO();
        vo.setDailyInstanceStats(statisticsMapper.dailyInstanceStats(days));
        vo.setDailyTaskStats(statisticsMapper.dailyTaskStats(days));
        return vo;
    }

    @Override
    public FlowStatisticsVO getHotProcessRanking(int top) {
        FlowStatisticsVO vo = new FlowStatisticsVO();
        vo.setHotProcesses(statisticsMapper.hotProcessRanking(top));
        return vo;
    }

    @Override
    public FlowStatisticsVO getAssigneeWorkload() {
        FlowStatisticsVO vo = new FlowStatisticsVO();
        vo.setAssigneeWorkloads(statisticsMapper.assigneeWorkload());
        return vo;
    }

    @Override
    public FlowStatisticsVO getFullReport(int days) {
        FlowStatisticsVO overview = getDashboardOverview();
        overview.setCategoryStats(statisticsMapper.countByCategory());
        overview.setDailyInstanceStats(statisticsMapper.dailyInstanceStats(days));
        overview.setDailyTaskStats(statisticsMapper.dailyTaskStats(days));
        overview.setHotProcesses(statisticsMapper.hotProcessRanking(10));
        overview.setAssigneeWorkloads(statisticsMapper.assigneeWorkload());
        overview.setAvgProcessDuration(statisticsMapper.avgProcessDuration());
        overview.setAvgTaskDuration(statisticsMapper.avgTaskDuration());
        return overview;
    }
}
