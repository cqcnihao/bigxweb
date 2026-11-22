package com.cqcnihao.bigx.flow.mapper;

import com.cqcnihao.bigx.flow.vo.FlowStatisticsVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 流程统计 Mapper（自定义 SQL 优化复杂聚合查询）
 *
 * @author bigweb
 */
@Mapper
public interface FlowStatisticsMapper {

    /** 按分类统计流程定义数量 */
    List<FlowStatisticsVO.CategoryStat> countByCategory();

    /** 按日期统计流程实例创建数 */
    List<FlowStatisticsVO.DateStat> dailyInstanceStats(@Param("days") int days);

    /** 按日期统计任务完成数 */
    List<FlowStatisticsVO.DateStat> dailyTaskStats(@Param("days") int days);

    /** 热门流程排行（按实例数降序） */
    List<FlowStatisticsVO.ProcessRank> hotProcessRanking(@Param("top") int top);

    /** 审批人工作量统计 */
    List<FlowStatisticsVO.AssigneeWorkload> assigneeWorkload();

    /** 计算平均流程耗时（毫秒） */
    Long avgProcessDuration();

    /** 计算平均任务耗时（毫秒） */
    Long avgTaskDuration();

    /** 统计概览（一条 SQL 返回所有 count） */
    FlowStatisticsVO dashboardOverview();
}
