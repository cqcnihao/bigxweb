package com.cqcnihao.bigx.flow.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.cqcnihao.bigx.common.Result;
import com.cqcnihao.bigx.encrypt.annotation.SmEncrypt;
import com.cqcnihao.bigx.web.common.controller.BaseController;
import com.cqcnihao.bigx.flow.entity.FlowEscalation;
import com.cqcnihao.bigx.flow.entity.FlowEscalationLog;
import com.cqcnihao.bigx.flow.mapper.FlowEscalationLogMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cqcnihao.bigx.flow.service.FlowEscalationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 自动升级管理控制器
 * 
 * @author bigweb
 */
@Slf4j
@RestController
@RequestMapping("/flow/escalation")
@Tag(name = "自动升级管理", description = "超时自动升级规则配置")
@SmEncrypt
@RequiredArgsConstructor
@SaCheckLogin
public class FlowEscalationController extends BaseController {
    private final FlowEscalationService escalationService;

    private final FlowEscalationLogMapper escalationLogMapper;

    /**
     * 分页查询升级规则
     */
    @GetMapping("/page")
    @Operation(summary = "分页查询升级规则")
    @SaCheckPermission("flow:escalation:list")
    public Result<IPage<FlowEscalation>> page(
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") int pageNum,
            @Parameter(description = "每页数量") @RequestParam(defaultValue = "10") int pageSize,
            @Parameter(description = "关键词") @RequestParam(required = false) String keyword,
            @Parameter(description = "状态") @RequestParam(required = false) Integer status) {
        IPage<FlowEscalation> page = escalationService.page(pageNum, pageSize, keyword, status);
        return Result.success(page);
    }

    /**
     * 根据ID查询升级规则
     */
    @GetMapping("/{id}")
    @Operation(summary = "根据ID查询升级规则")
    @SaCheckPermission("flow:escalation:view")
    public Result<FlowEscalation> getById(
            @Parameter(description = "规则ID") @PathVariable Long id) {
        FlowEscalation escalation = escalationService.getById(id);
        return Result.success(escalation);
    }

    /**
     * 创建升级规则
     */
    @PostMapping
    @Operation(summary = "创建升级规则")
    @SaCheckPermission("flow:escalation:create")
    public Result<Long> create(
            @RequestBody FlowEscalation escalation,
            @RequestParam Long userId,
            @RequestParam(required = false) String userName) {
        Long id = escalationService.create(escalation, userId, userName);
        return Result.success(id);
    }

    /**
     * 更新升级规则
     */
    @PutMapping("/{id}")
    @Operation(summary = "更新升级规则")
    @SaCheckPermission("flow:escalation:update")
    public Result<Void> update(
            @Parameter(description = "规则ID") @PathVariable Long id,
            @RequestBody FlowEscalation escalation) {
        escalation.setId(id);
        escalationService.update(escalation);
        return Result.success();
    }

    /**
     * 删除升级规则
     */
    @DeleteMapping("/{id}")
    @Operation(summary = "删除升级规则")
    @SaCheckPermission("flow:escalation:delete")
    public Result<Void> delete(
            @Parameter(description = "规则ID") @PathVariable Long id) {
        escalationService.delete(id);
        return Result.success();
    }

    /**
     * 启用/禁用升级规则
     */
    @PutMapping("/{id}/status")
    @Operation(summary = "启用/禁用升级规则")
    @SaCheckPermission("flow:escalation:update")
    public Result<Void> toggleStatus(
            @Parameter(description = "规则ID") @PathVariable Long id,
            @Parameter(description = "状态（1-启用，0-禁用）") @RequestParam Integer status) {
        escalationService.toggleStatus(id, status);
        return Result.success();
    }

    /**
     * 手动触发升级检查
     */
    @PostMapping("/check")
    @Operation(summary = "手动触发升级检查")
    @SaCheckPermission("flow:escalation:execute")
    public Result<Void> manualCheck() {
        escalationService.checkAndExecuteEscalation();
        return Result.success();
    }

    /**
     * 分页查询升级日志
     */
    @GetMapping("/logs")
    @Operation(summary = "查询升级日志", description = "分页查询自动升级触发日志")
    @SaCheckPermission("flow:escalation:list")
    public Result<IPage<FlowEscalationLog>> pageLogs(
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") int pageNum,
            @Parameter(description = "每页数量") @RequestParam(defaultValue = "10") int pageSize,
            @Parameter(description = "升级规则ID") @RequestParam(required = false) Long escalationId,
            @Parameter(description = "状态(success/failed)") @RequestParam(required = false) String status) {
        Page<FlowEscalationLog> page = new Page<>(pageNum, pageSize);
        LambdaQueryWrapper<FlowEscalationLog> wrapper = new LambdaQueryWrapper<>();
        if (escalationId != null) {
            wrapper.eq(FlowEscalationLog::getEscalationId, escalationId);
        }
        if (status != null && !status.isEmpty()) {
            wrapper.eq(FlowEscalationLog::getStatus, status);
        }
        wrapper.orderByDesc(FlowEscalationLog::getTriggerTime);
        IPage<FlowEscalationLog> result = escalationLogMapper.selectPage(page, wrapper);
        return Result.success(result);
    }
}
