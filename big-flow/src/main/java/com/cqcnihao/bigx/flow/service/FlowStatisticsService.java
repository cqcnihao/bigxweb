package com.cqcnihao.bigx.flow.service;

import com.cqcnihao.bigx.flow.vo.FlowStatisticsVO;

/**
 * 流程统计服务接口
 * 提供流程监控仪表板和统计分析能力
 * 
 * @author bigweb
 */
public interface FlowStatisticsService {

    /**
     * 获取仪表板概览数据
     * 
     * @return 统计数据
     */
    FlowStatisticsVO getDashboardOverview();

    /**
     * 获取分类统计
     * 
     * @return 统计数据
     */
    FlowStatisticsVO getCategoryStats();

    /**
     * 获取每日趋势统计
     * 
     * @param days 最近天数（7/30）
     * @return 统计数据
     */
    FlowStatisticsVO getDailyTrends(int days);

    /**
     * 获取热门流程排行
     * 
     * @param top 排行数量
     * @return 统计数据
     */
    FlowStatisticsVO getHotProcessRanking(int top);

    /**
     * 获取审批人工作量统计
     * 
     * @return 统计数据
     */
    FlowStatisticsVO getAssigneeWorkload();

    /**
     * 获取综合统计报告
     * 
     * @param days 最近天数
     * @return 完整统计数据
     */
    FlowStatisticsVO getFullReport(int days);
}
