package com.cqcnihao.bigx.flow.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cqcnihao.bigx.common.Result;
import com.cqcnihao.bigx.encrypt.annotation.SmEncrypt;
import com.cqcnihao.bigx.web.common.controller.BaseController;
import com.cqcnihao.bigx.flow.service.SseConnectionManager;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * SSE 实时消息推送控制器
 * 
 * @author bigweb
 */
@Slf4j
@RestController
@RequestMapping("/flow/sse")
@Tag(name = "SSE实时消息推送", description = "提供实时通知、进度推送等功能")
@SmEncrypt
@RequiredArgsConstructor
@SaCheckLogin
public class SseController extends BaseController {
    private final SseConnectionManager sseConnectionManager;

    /**
     * 建立 SSE 连接
     */
    @GetMapping(value = "/connect", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @Operation(summary = "建立SSE连接", description = "用户订阅实时消息推送")
    public SseEmitter connect(
            @Parameter(description = "用户ID") @RequestParam String userId) {
        log.info("用户请求建立SSE连接: userId={}", userId);
        return sseConnectionManager.createConnection(userId);
    }

    /**
     * 关闭 SSE 连接
     */
    @PostMapping("/disconnect")
    @Operation(summary = "关闭SSE连接")
    public Result<Void> disconnect(
            @Parameter(description = "用户ID") @RequestParam String userId) {
        sseConnectionManager.closeConnection(userId);
        return Result.success();
    }

    /**
     * 获取当前连接数（管理员专用）
     */
    @GetMapping("/connections")
    @Operation(summary = "获取当前SSE连接数")
    @SaCheckPermission("flow:notification:manage")
    public Result<Integer> getConnectionCount() {
        int count = sseConnectionManager.getConnectionCount();
        return Result.success(count);
    }

    /**
     * 检查用户是否已连接
     */
    @GetMapping("/check")
    @Operation(summary = "检查用户SSE连接状态")
    public Result<Boolean> checkConnection(
            @Parameter(description = "用户ID") @RequestParam String userId) {
        boolean connected = sseConnectionManager.isConnected(userId);
        return Result.success(connected);
    }

    /**
     * 发送测试消息
     */
    @PostMapping("/test")
    @Operation(summary = "发送测试消息")
    @SaCheckPermission("flow:notification:manage")
    public Result<Boolean> sendTestMessage(
            @Parameter(description = "用户ID") @RequestParam String userId,
            @Parameter(description = "消息内容") @RequestParam String message) {
        boolean success = sseConnectionManager.sendMessage(userId, "test", message);
        return Result.success(success);
    }
}
