package com.cqcnihao.bigx.flow.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.cqcnihao.bigx.common.Result;
import com.cqcnihao.bigx.encrypt.annotation.SmEncrypt;
import com.cqcnihao.bigx.web.common.controller.BaseController;
import com.cqcnihao.bigx.web.common.annotation.OperationLog;
import com.cqcnihao.bigx.flow.entity.FlowNotification;
import com.cqcnihao.bigx.flow.service.FlowNotificationMessageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

/**
 * 消息中心控制器
 * <p>
 * 用户查看/标记历史通知（离线通知持久化查询）
 *
 * @author bigweb
 */
@Slf4j
@RestController
@RequestMapping("/flow/notification")
@Tag(name = "消息中心", description = "用户历史通知查询、已读标记、未读数统计")
@SmEncrypt
@RequiredArgsConstructor
@SaCheckLogin
public class FlowNotificationController extends BaseController {
    private final FlowNotificationMessageService notificationMessageService;

    /**
     * 校验 userId 与当前登录用户一致，防止水平越权
     */
    private void assertUserIdMatch(String userId) {
        String loginId = String.valueOf(StpUtil.getLoginIdDefaultNull());
        if (!userId.equals(loginId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "不允许操作其他用户的通知");
        }
    }

    @GetMapping("/page")
    @Operation(summary = "分页查询我的通知", description = "分页查询当前用户的历史通知")
    @SaCheckPermission("flow:notification:manage")
    public Result<IPage<FlowNotification>> page(
            @Parameter(description = "用户ID") @RequestParam String userId,
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") int pageNum,
            @Parameter(description = "每页大小") @RequestParam(defaultValue = "10") int pageSize,
            @Parameter(description = "通知类型") @RequestParam(required = false) String type) {
        log.info("分页查询通知: userId={}, pageNum={}, pageSize={}", userId, pageNum, pageSize);
        assertUserIdMatch(userId);
        IPage<FlowNotification> page = notificationMessageService.pageByUser(userId, pageNum, pageSize, type);
        return Result.success(page);
    }

    @GetMapping("/unread-count")
    @Operation(summary = "获取未读数", description = "获取当前用户的未读通知数量")
    @SaCheckPermission("flow:notification:manage")
    public Result<Map<String, Long>> unreadCount(
            @Parameter(description = "用户ID") @RequestParam String userId) {
        assertUserIdMatch(userId);
        long count = notificationMessageService.countUnread(userId);
        return Result.success(Map.of("unread", count));
    }

    @PostMapping("/read/{id}")
    @Operation(summary = "标记已读", description = "将指定通知标记为已读")
    @SaCheckPermission("flow:notification:manage")
    public Result<Void> markRead(
            @PathVariable Long id,
            @Parameter(description = "用户ID") @RequestParam String userId) {
        log.info("标记已读: id={}, userId={}", id, userId);
        assertUserIdMatch(userId);
        notificationMessageService.markRead(id, userId);
        return Result.success();
    }

    @PostMapping("/read-all")
    @Operation(summary = "全部标记已读", description = "将当前用户的所有通知标记为已读")
    @SaCheckPermission("flow:notification:manage")
    public Result<Void> markAllRead(
            @Parameter(description = "用户ID") @RequestParam String userId) {
        log.info("全部标记已读: userId={}", userId);
        assertUserIdMatch(userId);
        notificationMessageService.markAllRead(userId);
        return Result.success();
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "删除通知", description = "删除指定通知记录（仅允许删除自己的通知）")
    @SaCheckPermission("flow:notification:manage")
    @OperationLog(module = "消息中心", operationType= "delete", description = "删除通知")
    public Result<Void> delete(
            @PathVariable Long id,
            @Parameter(description = "用户ID") @RequestParam String userId) {
        log.info("删除通知: id={}, userId={}", id, userId);
        assertUserIdMatch(userId);
        notificationMessageService.deleteNotification(id, userId);
        return Result.success();
    }
}
