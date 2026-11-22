package com.cqcnihao.bigx.flow.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.cqcnihao.bigx.common.Result;
import com.cqcnihao.bigx.encrypt.annotation.SmEncrypt;
import com.cqcnihao.bigx.web.common.controller.BaseController;
import com.cqcnihao.bigx.web.common.annotation.OperationLog;
import com.cqcnihao.bigx.flow.entity.FlowOperationLog;
import com.cqcnihao.bigx.flow.service.FlowOperationLogService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 流程操作日志控制器
 *
 * @author bigweb
 */
@Slf4j
@RestController
@RequestMapping("/flow/operation-log")
@Tag(name = "操作日志查询", description = "流程操作日志的分页查询与清理")
@SmEncrypt
@RequiredArgsConstructor
@SaCheckLogin
public class FlowOperationLogController extends BaseController {
    private final FlowOperationLogService flowOperationLogService;

    @GetMapping("/page")
    @Operation(summary = "分页查询操作日志", description = "按模块、类型、状态分页查询操作日志")
    @SaCheckPermission("flow:log:list")
    public Result<IPage<FlowOperationLog>> page(
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") int pageNum,
            @Parameter(description = "每页大小") @RequestParam(defaultValue = "10") int pageSize,
            @Parameter(description = "模块") @RequestParam(required = false) String module,
            @Parameter(description = "操作类型") @RequestParam(required = false) String type,
            @Parameter(description = "状态") @RequestParam(required = false) String status) {
        log.info("分页查询操作日志: pageNum={}, pageSize={}, module={}, type={}, status={}", pageNum, pageSize, module, type, status);
        IPage<FlowOperationLog> page = flowOperationLogService.pageLogs(pageNum, pageSize, module, type, status);
        return Result.success(page);
    }

    @GetMapping("/{id}")
    @Operation(summary = "查询操作日志详情", description = "根据ID查询操作日志详情")
    @SaCheckPermission("flow:log:list")
    public Result<FlowOperationLog> getById(
            @Parameter(description = "日志ID") @PathVariable Long id) {
        log.info("查询操作日志详情: id={}", id);
        FlowOperationLog logEntry = flowOperationLogService.getById(id);
        return Result.success(logEntry);
    }

    @PostMapping("/clean")
    @Operation(summary = "清理过期日志", description = "手动清理指定天数之前的操作日志")
    @SaCheckPermission("flow:log:clean")
    @OperationLog(module = "操作日志", operationType= "clean", description = "清理过期操作日志")
    public Result<Integer> clean(
            @Parameter(description = "清理多少天之前的日志") @RequestParam(defaultValue = "90") int beforeDays) {
        log.info("手动清理操作日志: beforeDays={}", beforeDays);
        int count = flowOperationLogService.cleanOldLogs(beforeDays);
        return Result.success(count);
    }

    @GetMapping("/stats")
    @Operation(summary = "操作日志统计", description = "按用户/模块/时间统计操作日志")
    @SaCheckPermission("flow:log:stats")
    public Result<java.util.Map<String, Object>> stats(
            @Parameter(description = "开始日期") @RequestParam(required = false) String startDate,
            @Parameter(description = "结束日期") @RequestParam(required = false) String endDate) {
        log.info("查询操作日志统计: startDate={}, endDate={}", startDate, endDate);
        return Result.success(flowOperationLogService.getStats(startDate, endDate));
    }

    @GetMapping("/export")
    @Operation(summary = "导出操作日志", description = "导出操作日志为Excel或CSV格式")
    @SaCheckPermission("flow:log:export")
    public Result<String> export(
            @Parameter(description = "导出格式（excel/csv）") @RequestParam(defaultValue = "excel") String format,
            @Parameter(description = "模块") @RequestParam(required = false) String module,
            @Parameter(description = "开始日期") @RequestParam(required = false) String startDate,
            @Parameter(description = "结束日期") @RequestParam(required = false) String endDate) {
        log.info("导出操作日志: format={}, module={}", format, module);
        String filePath = flowOperationLogService.exportLogs(format, module, startDate, endDate);
        return Result.success(filePath);
    }

    @GetMapping("/chart")
    @Operation(summary = "日志可视化数据", description = "获取用于图表展示的统计数据")
    @SaCheckPermission("flow:log:stats")
    public Result<java.util.Map<String, Object>> chartData(
            @Parameter(description = "图表类型（daily/weekly/monthly/byModule/byUser）") @RequestParam(defaultValue = "daily") String type,
            @Parameter(description = "开始日期") @RequestParam(required = false) String startDate,
            @Parameter(description = "结束日期") @RequestParam(required = false) String endDate) {
        log.info("查询日志可视化数据: type={}", type);
        return Result.success(flowOperationLogService.getChartData(type, startDate, endDate));
    }
}
