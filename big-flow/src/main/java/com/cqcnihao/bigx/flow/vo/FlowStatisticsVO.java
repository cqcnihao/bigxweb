package com.cqcnihao.bigx.flow.vo;

import lombok.Data;
import lombok.experimental.Accessors;

import java.util.List;
import java.util.Map;

/**
 * 流程统计视图对象
 * 用于流程监控仪表板和统计分析
 * 
 * @author bigweb
 */
@Data
@Accessors(chain = true)
public class FlowStatisticsVO {

    /** 总流程定义数 */
    private Long totalDefinitions;

    /** 已发布流程数 */
    private Long publishedDefinitions;

    /** 总流程实例数 */
    private Long totalInstances;

    /** 进行中实例数 */
    private Long runningInstances;

    /** 已完成实例数 */
    private Long completedInstances;

    /** 已终止实例数 */
    private Long terminatedInstances;

    /** 总任务数 */
    private Long totalTasks;

    /** 待办理任务数 */
    private Long pendingTasks;

    /** 已完成任务数 */
    private Long completedTasks;

    /** 超时任务数 */
    private Long timeoutTasks;

    /** 平均流程耗时（毫秒） */
    private Long avgProcessDuration;

    /** 平均任务耗时（毫秒） */
    private Long avgTaskDuration;

    /** 按分类统计流程数 */
    private List<CategoryStat> categoryStats;

    /** 按日期统计流程实例数（最近7天/30天） */
    private List<DateStat> dailyInstanceStats;

    /** 按日期统计任务完成数 */
    private List<DateStat> dailyTaskStats;

    /** 热门流程排行（启动次数最多的流程） */
    private List<ProcessRank> hotProcesses;

    /** 审批人工作量排行 */
    private List<AssigneeWorkload> assigneeWorkloads;

    /**
     * 分类统计
     */
    @Data
    @Accessors(chain = true)
    public static class CategoryStat {
        private String category;
        private String categoryName;
        private Long count;
    }

    /**
     * 日期统计
     */
    @Data
    @Accessors(chain = true)
    public static class DateStat {
        private String date;
        private Long count;
    }

    /**
     * 流程排行
     */
    @Data
    @Accessors(chain = true)
    public static class ProcessRank {
        private Long flowDefinitionId;
        private String flowName;
        private String category;
        private Long instanceCount;
    }

    /**
     * 审批人工作量
     */
    @Data
    @Accessors(chain = true)
    public static class AssigneeWorkload {
        private String assignee;
        private String assigneeName;
        private Long completedCount;
        private Long pendingCount;
        private Long avgDuration;
    }
}
