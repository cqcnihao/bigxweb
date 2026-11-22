package com.cqcnihao.bigx.flow.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cqcnihao.bigx.common.Result;
import com.cqcnihao.bigx.encrypt.annotation.SmEncrypt;
import com.cqcnihao.bigx.web.common.controller.BaseController;
import com.cqcnihao.bigx.web.common.annotation.OperationLog;
import com.cqcnihao.bigx.flow.entity.FlowTask;
import com.cqcnihao.bigx.flow.service.FlowStatisticsService;
import com.cqcnihao.bigx.flow.service.FlowTimeoutReminderService;
import com.cqcnihao.bigx.flow.vo.FlowStatisticsVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 流程统计与监控仪表板控制器
 * 
 * @author bigweb
 */
@Slf4j
@RestController
@RequestMapping("/flow/statistics")
@Tag(name = "流程统计与监控", description = "流程监控仪表板、统计分析、超时提醒")
@SmEncrypt
@RequiredArgsConstructor
@SaCheckLogin
public class FlowStatisticsController extends BaseController {
    private final FlowStatisticsService flowStatisticsService;

    private final FlowTimeoutReminderService flowTimeoutReminderService;

    // ==================== 仪表板 ====================

    @GetMapping("/dashboard")
    @Operation(summary = "仪表板概览", description = "获取流程监控仪表板概览数据")
    @SaCheckPermission("flow:statistics:dashboard")
    public Result<FlowStatisticsVO> dashboard() {
        log.info("获取仪表板概览");
        return Result.success(flowStatisticsService.getDashboardOverview());
    }

    @GetMapping("/dashboard/full")
    @Operation(summary = "完整仪表板", description = "获取完整的仪表板数据（包含趋势图、排行等）")
    @SaCheckPermission("flow:statistics:dashboard")
    public Result<FlowStatisticsVO> fullDashboard(
            @Parameter(description = "趋势天数(7/30)") @RequestParam(defaultValue = "7") int days) {
        log.info("获取完整仪表板: days={}", days);
        return Result.success(flowStatisticsService.getFullReport(days));
    }

    // ==================== 统计分析 ====================

    @GetMapping("/category")
    @Operation(summary = "分类统计", description = "按分类统计流程定义数量")
    @SaCheckPermission("flow:statistics:dashboard")
    public Result<FlowStatisticsVO> categoryStats() {
        return Result.success(flowStatisticsService.getCategoryStats());
    }

    @GetMapping("/trends")
    @Operation(summary = "趋势统计", description = "获取每日流程实例和任务完成趋势")
    @SaCheckPermission("flow:statistics:dashboard")
    public Result<FlowStatisticsVO> dailyTrends(
            @Parameter(description = "天数(7/30)") @RequestParam(defaultValue = "7") int days) {
        return Result.success(flowStatisticsService.getDailyTrends(days));
    }

    @GetMapping("/hot-process")
    @Operation(summary = "热门流程排行", description = "获取启动次数最多的流程排行")
    @SaCheckPermission("flow:statistics:dashboard")
    public Result<FlowStatisticsVO> hotProcessRanking(
            @Parameter(description = "排行数量") @RequestParam(defaultValue = "10") int top) {
        return Result.success(flowStatisticsService.getHotProcessRanking(top));
    }

    @GetMapping("/workload")
    @Operation(summary = "审批人工作量", description = "获取审批人工作量统计排行")
    @SaCheckPermission("flow:statistics:dashboard")
    public Result<FlowStatisticsVO> assigneeWorkload() {
        return Result.success(flowStatisticsService.getAssigneeWorkload());
    }

    // ==================== 超时提醒 ====================

    @GetMapping("/timeout/tasks")
    @Operation(summary = "超时任务列表", description = "获取当前所有超时的待办任务")
    @SaCheckPermission("flow:statistics:timeout")
    public Result<List<FlowTask>> timeoutTasks() {
        return Result.success(flowTimeoutReminderService.getTimeoutTasks());
    }

    @GetMapping("/timeout/upcoming")
    @Operation(summary = "即将超时任务", description = "获取即将超时的任务列表")
    @SaCheckPermission("flow:statistics:timeout")
    public Result<List<FlowTask>> upcomingTimeoutTasks(
            @Parameter(description = "在多少小时内即将超时") @RequestParam(defaultValue = "4") int withinHours) {
        return Result.success(flowTimeoutReminderService.getUpcomingTimeoutTasks(withinHours));
    }

    @PostMapping("/timeout/scan")
    @Operation(summary = "手动触发超时扫描", description = "手动触发超时任务扫描和提醒")
    @SaCheckPermission("flow:statistics:timeout")
    @OperationLog(module = "超时监控", operationType= "scan", description = "手动触发超时扫描")
    public Result<Map<String, Object>> manualScan() {
        log.info("手动触发超时扫描");
        return Result.success(flowTimeoutReminderService.scanAndRemind());
    }
}
