package com.cqcnihao.bigx.flow.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.cqcnihao.bigx.common.Result;
import com.cqcnihao.bigx.encrypt.annotation.SmEncrypt;
import com.cqcnihao.bigx.web.common.controller.BaseController;
import com.cqcnihao.bigx.flow.entity.FlowWebhook;
import com.cqcnihao.bigx.flow.service.FlowWebhookService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import com.cqcnihao.bigx.flow.entity.FlowWebhookLog;
import com.cqcnihao.bigx.flow.mapper.FlowWebhookLogMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import java.util.Map;

/**
 * Webhook管理控制器
 * 
 * @author bigweb
 */
@Slf4j
@RestController
@RequestMapping("/flow/webhook")
@Tag(name = "Webhook管理", description = "Webhook配置的增删改查和触发")
@SmEncrypt
@RequiredArgsConstructor
@SaCheckLogin
public class FlowWebhookController extends BaseController {
    private final FlowWebhookService webhookService;

    private final FlowWebhookLogMapper webhookLogMapper;

    /**
     * 分页查询Webhook列表
     */
    @GetMapping("/page")
    @Operation(summary = "分页查询Webhook列表")
    @SaCheckPermission("flow:webhook:list")
    public Result<IPage<FlowWebhook>> page(
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") int pageNum,
            @Parameter(description = "每页数量") @RequestParam(defaultValue = "10") int pageSize,
            @Parameter(description = "关键词") @RequestParam(required = false) String keyword,
            @Parameter(description = "状态") @RequestParam(required = false) Integer status) {
        IPage<FlowWebhook> page = webhookService.page(pageNum, pageSize, keyword, status);
        return Result.success(page);
    }

    /**
     * 根据ID查询Webhook
     */
    @GetMapping("/{id}")
    @Operation(summary = "根据ID查询Webhook")
    @SaCheckPermission("flow:webhook:view")
    public Result<FlowWebhook> getById(
            @Parameter(description = "Webhook ID") @PathVariable Long id) {
        FlowWebhook webhook = webhookService.getById(id);
        return Result.success(webhook);
    }

    /**
     * 创建Webhook
     */
    @PostMapping
    @Operation(summary = "创建Webhook")
    @SaCheckPermission("flow:webhook:create")
    public Result<Long> create(
            @RequestBody FlowWebhook webhook,
            @RequestParam Long userId,
            @RequestParam(required = false) String userName) {
        Long id = webhookService.create(webhook, userId, userName);
        return Result.success(id);
    }

    /**
     * 更新Webhook
     */
    @PutMapping("/{id}")
    @Operation(summary = "更新Webhook")
    @SaCheckPermission("flow:webhook:update")
    public Result<Void> update(
            @Parameter(description = "Webhook ID") @PathVariable Long id,
            @RequestBody FlowWebhook webhook) {
        webhook.setId(id);
        webhookService.update(webhook);
        return Result.success();
    }

    /**
     * 删除Webhook
     */
    @DeleteMapping("/{id}")
    @Operation(summary = "删除Webhook")
    @SaCheckPermission("flow:webhook:delete")
    public Result<Void> delete(
            @Parameter(description = "Webhook ID") @PathVariable Long id) {
        webhookService.delete(id);
        return Result.success();
    }

    /**
     * 启用/禁用Webhook
     */
    @PutMapping("/{id}/status")
    @Operation(summary = "启用/禁用Webhook")
    @SaCheckPermission("flow:webhook:update")
    public Result<Void> toggleStatus(
            @Parameter(description = "Webhook ID") @PathVariable Long id,
            @Parameter(description = "状态（1-启用，0-禁用）") @RequestParam Integer status) {
        webhookService.toggleStatus(id, status);
        return Result.success();
    }

    /**
     * 测试Webhook连接
     */
    @PostMapping("/{id}/test")
    @Operation(summary = "测试Webhook连接")
    @SaCheckPermission("flow:webhook:test")
    public Result<Boolean> testConnection(
            @Parameter(description = "Webhook ID") @PathVariable Long id) {
        boolean success = webhookService.testConnection(id);
        return Result.success(success);
    }

    /**
     * 手动触发Webhook
     */
    @PostMapping("/trigger")
    @Operation(summary = "手动触发Webhook")
    @SaCheckPermission("flow:webhook:trigger")
    public Result<Void> trigger(
            @Parameter(description = "事件类型") @RequestParam String eventType,
            @RequestBody Map<String, Object> data) {
        webhookService.triggerWebhook(eventType, data);
        return Result.success();
    }

    /**
     * 分页查询 Webhook 触发日志
     */
    @GetMapping("/logs")
    @Operation(summary = "查询Webhook日志", description = "分页查询Webhook触发日志记录")
    @SaCheckPermission("flow:webhook:list")
    public Result<IPage<FlowWebhookLog>> pageLogs(
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") int pageNum,
            @Parameter(description = "每页数量") @RequestParam(defaultValue = "10") int pageSize,
            @Parameter(description = "Webhook ID") @RequestParam(required = false) Long webhookId,
            @Parameter(description = "状态(success/failed)") @RequestParam(required = false) String status) {
        Page<FlowWebhookLog> page = new Page<>(pageNum, pageSize);
        LambdaQueryWrapper<FlowWebhookLog> wrapper = new LambdaQueryWrapper<>();
        if (webhookId != null) {
            wrapper.eq(FlowWebhookLog::getWebhookId, webhookId);
        }
        if (status != null && !status.isEmpty()) {
            wrapper.eq(FlowWebhookLog::getStatus, status);
        }
        wrapper.orderByDesc(FlowWebhookLog::getTriggerTime);
        IPage<FlowWebhookLog> result = webhookLogMapper.selectPage(page, wrapper);
        return Result.success(result);
    }
}
