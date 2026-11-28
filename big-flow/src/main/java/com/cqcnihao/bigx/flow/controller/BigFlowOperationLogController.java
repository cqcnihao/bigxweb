package com.cqcnihao.bigx.flow.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cqcnihao.bigx.common.Result;
import com.cqcnihao.bigx.encrypt.annotation.SmEncrypt;
import com.cqcnihao.bigx.web.common.controller.BaseController;
import com.cqcnihao.bigx.web.common.annotation.OperationLog;
import com.cqcnihao.bigx.web.common.entity.OperationLogEntity;
import com.cqcnihao.bigx.web.common.mapper.OperationLogMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;

/**
 * 流程中心非业务操作日志控制器
 * <p>
 * 数据源为 @OperationLog 切面写入的通用 {@code operation_log} 表（API 审计：
 * 请求/响应/耗时/TraceId 等），由 {@code OperationLogMapper} 直接查询。
 * <p>
 * 业务级流程操作日志（{@code flow_operation_log}：审批/发起/转办等动作历史）
 * 由 {@link FlowBizOperationLogController} 单独提供，不在本控制器范围。
 *
 * @author bigweb
 */
@Slf4j
@RestController
@RequestMapping("/flow/operation-log")
@Tag(name = "流程中心操作日志", description = "流程中心非业务操作日志（通用 API 审计）的分页查询与清理")
@SmEncrypt
@RequiredArgsConstructor
@SaCheckLogin
public class BigFlowOperationLogController extends BaseController {
    private final OperationLogMapper operationLogMapper;

    /** 分页查询流程中心非业务操作日志（通用 operation_log 表） */
    @GetMapping("/page")
    @Operation(summary = "分页查询操作日志", description = "按模块、类型、状态分页查询操作日志")
    @SaCheckPermission("flow:log:list")
    public Result<IPage<OperationLogEntity>> page(
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") int current,
            @Parameter(description = "每页大小") @RequestParam(defaultValue = "10") int size,
            @Parameter(description = "模块（模糊）") @RequestParam(required = false) String module,
            @Parameter(description = "操作类型") @RequestParam(required = false) String type,
            @Parameter(description = "状态（SUCCESS/FAIL）") @RequestParam(required = false) String status) {
        log.info("分页查询操作日志: current={}, size={}, module={}, type={}, status={}", current, size, module, type, status);
        LambdaQueryWrapper<OperationLogEntity> wrapper = new LambdaQueryWrapper<>();
        if (module != null && !module.isBlank()) {
            wrapper.like(OperationLogEntity::getModule, module);
        }
        if (type != null && !type.isBlank()) {
            wrapper.eq(OperationLogEntity::getOperationType, type);
        }
        if (status != null && !status.isBlank()) {
            wrapper.eq(OperationLogEntity::getResponseStatus, status);
        }
        wrapper.orderByDesc(OperationLogEntity::getCreateTime);
        IPage<OperationLogEntity> page = operationLogMapper.selectPage(
                new Page<>(current, Math.min(size, 200)), wrapper);
        return Result.success(page);
    }

    @GetMapping("/{id}")
    @Operation(summary = "查询操作日志详情", description = "根据ID查询操作日志详情")
    @SaCheckPermission("flow:log:list")
    public Result<OperationLogEntity> getById(
            @Parameter(description = "日志ID") @PathVariable Long id) {
        log.info("查询操作日志详情: id={}", id);
        return Result.success(operationLogMapper.selectById(id));
    }

    /** 操作日志统计（总数/成功/失败/成功率），供"操作日志"页面统计卡片 */
    @GetMapping("/stats")
    @Operation(summary = "操作日志统计", description = "统计操作日志总数、成功数、失败数与成功率")
    @SaCheckPermission("flow:log:list")
    public Result<java.util.Map<String, Object>> stats() {
        long totalCount = operationLogMapper.selectCount(null);
        long failCount = operationLogMapper.selectCount(
                new LambdaQueryWrapper<OperationLogEntity>()
                        .ne(OperationLogEntity::getResponseStatus, "SUCCESS"));
        java.util.Map<String, Object> stats = new java.util.LinkedHashMap<>();
        stats.put("totalCount", totalCount);
        stats.put("successCount", totalCount - failCount);
        stats.put("failCount", failCount);
        stats.put("successRate", totalCount > 0
                ? String.format("%.2f%%", (double) (totalCount - failCount) / totalCount * 100) : "0%");
        return Result.success(stats);
    }

    @PostMapping("/clean")
    @Operation(summary = "清理过期日志", description = "手动清理指定天数之前的操作日志")
    @SaCheckPermission("flow:log:clean")
    @OperationLog(module = "操作日志", operationType= "clean", description = "清理过期操作日志")
    public Result<Integer> clean(
            @Parameter(description = "清理多少天之前的日志") @RequestParam(defaultValue = "90") int beforeDays) {
        log.info("手动清理操作日志: beforeDays={}", beforeDays);
        // 与 page 端点同源：清理通用 operation_log 表
        LocalDateTime threshold = LocalDateTime.now().minusDays(beforeDays);
        int count = operationLogMapper.delete(
                new LambdaQueryWrapper<OperationLogEntity>()
                        .lt(OperationLogEntity::getCreateTime, threshold));
        return Result.success(count);
    }
}
