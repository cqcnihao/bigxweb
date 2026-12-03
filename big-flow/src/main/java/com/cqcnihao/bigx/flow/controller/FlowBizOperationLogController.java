package com.cqcnihao.bigx.flow.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.cqcnihao.bigx.common.Result;
import com.cqcnihao.bigx.common.dto.PageDTO;
import com.cqcnihao.bigx.encrypt.annotation.SmEncrypt;
import com.cqcnihao.bigx.web.common.controller.BaseController;
import com.cqcnihao.bigx.flow.entity.FlowOperationLog;
import com.cqcnihao.bigx.flow.service.FlowOperationLogService;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

/**
 * 业务级流程操作日志控制器：数据源 flow_operation_log（FlowBizLogAspect 自动写入），
 * 供"流程操作历史"页面使用。与 BigFlowOperationLogController（非业务 API 审计）分工明确。
 */
@Slf4j
@RestController
@RequestMapping("/flow/biz-log")
@Tag(name = "业务操作日志", description = "业务级流程操作日志的查询、统计与导出")
@SmEncrypt
@RequiredArgsConstructor
@SaCheckLogin
public class FlowBizOperationLogController extends BaseController {
    private final FlowOperationLogService flowOperationLogService;

    @GetMapping("/page")
    @SaCheckPermission("flow:log:list")
    public Result<IPage<FlowOperationLog>> page(
            PageDTO page,
            @RequestParam(required = false) String module,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String status) {
        log.info("分页查询业务操作日志: current={}, size={}, module={}, type={}, status={}", page.safeCurrent(), page.safeSize(), module, type, status);
        return Result.success(flowOperationLogService.pageLogs((int) page.safeCurrent(), (int) page.safeSize(), module, type, status));
    }

    @GetMapping("/stats")
    @SaCheckPermission("flow:log:stats")
    public Result<java.util.Map<String, Object>> stats(
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate) {
        log.info("查询业务操作日志统计: startDate={}, endDate={}", startDate, endDate);
        return Result.success(flowOperationLogService.getStats(startDate, endDate));
    }

    @GetMapping("/chart")
    @SaCheckPermission("flow:log:stats")
    public Result<java.util.Map<String, Object>> chartData(
            @RequestParam(defaultValue = "daily") String type,
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate) {
        log.info("查询业务日志可视化数据: type={}", type);
        return Result.success(flowOperationLogService.getChartData(type, startDate, endDate));
    }

    @GetMapping("/export")
    @SaCheckPermission("flow:log:export")
    public Result<String> export(
            @RequestParam(defaultValue = "excel") String format,
            @RequestParam(required = false) String module,
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate) {
        log.info("导出业务操作日志: format={}, module={}", format, module);
        return Result.success(flowOperationLogService.exportLogs(format, module, startDate, endDate));
    }
}
