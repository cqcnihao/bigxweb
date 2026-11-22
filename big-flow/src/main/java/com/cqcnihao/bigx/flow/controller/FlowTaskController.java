package com.cqcnihao.bigx.flow.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.cqcnihao.bigx.common.Result;
import com.cqcnihao.bigx.encrypt.annotation.SmEncrypt;
import com.cqcnihao.bigx.web.common.controller.BaseController;
import com.cqcnihao.bigx.core.exception.BusinessException;
import com.cqcnihao.bigx.web.common.annotation.OperationLog;
import com.cqcnihao.bigx.flow.dto.AddSignRequest;
import com.cqcnihao.bigx.flow.dto.BatchCompleteTaskRequest;
import com.cqcnihao.bigx.flow.dto.CompleteTaskRequest;
import com.cqcnihao.bigx.flow.dto.RejectRequest;
import com.cqcnihao.bigx.flow.dto.TransferTaskRequest;
import com.cqcnihao.bigx.flow.entity.FlowTask;
import com.cqcnihao.bigx.flow.service.FlowTaskService;
import com.cqcnihao.bigx.flow.vo.BatchOperationResult;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

/**
 * 流程任务控制器
 * 
 * @author bigweb
 */
@Slf4j
@RestController
@RequestMapping("/flow/task")
@Tag(name = "流程任务管理", description = "任务的拾取、办理、转办、委派等操作")
@SmEncrypt
@RequiredArgsConstructor
@SaCheckLogin
public class FlowTaskController extends BaseController {
    private final FlowTaskService flowTaskService;

    /**
     * 校验参数用户ID与登录身份一致，防止越权查看他人数据
     */
    private void assertUserIdMatch(String userId) {
        String loginId = String.valueOf(StpUtil.getLoginIdDefaultNull());
        if (!userId.equals(loginId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "不允许查看其他用户的数据");
        }
    }

    /**
     * 统一分页查询任务（待办 / 可认领 / 已办）
     */
    @GetMapping("/page")
    @Operation(summary = "统一分页查询任务", description = "根据 type 参数查询待办(pending)、可认领(claimable)或已办(completed)任务列表")
    @SaCheckPermission("flow:task:pending")
    public Result<IPage<FlowTask>> pageTasks(
            @Parameter(description = "任务类型：pending-待办 claimable-可认领 completed-已办")
                @RequestParam(defaultValue = "pending") String type,
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") int pageNum,
            @Parameter(description = "每页大小") @RequestParam(defaultValue = "10") int pageSize) {
        String userId = String.valueOf(StpUtil.getLoginIdAsString());
        log.info("统一分页查询任务: type={}, pageNum={}, pageSize={}, userId={}", type, pageNum, pageSize, userId);
        switch (type) {
            case "claimable":
                return Result.success(flowTaskService.pageClaimableTasks(pageNum, pageSize, userId));
            case "completed":
                return Result.success(flowTaskService.pageCompletedTasks(pageNum, pageSize, userId));
            case "pending":
            default:
                return Result.success(flowTaskService.pagePendingTasks(pageNum, pageSize, userId));
        }
    }

    /**
     * 查询待办任务
     */
    @GetMapping("/pending")
    @Operation(summary = "查询待办任务", description = "查询指定用户的待办任务列表")
    @SaCheckPermission("flow:task:pending")
    public Result<List<FlowTask>> pendingTasks(
            @Parameter(description = "办理人") @RequestParam String assignee) {
        log.info("查询待办任务: assignee={}", assignee);
        assertUserIdMatch(assignee);
        List<FlowTask> list = flowTaskService.pendingTasks(assignee);
        return Result.success(list);
    }

    /**
     * 分页查询待办任务
     */
    @GetMapping("/pending/page")
    @Operation(summary = "分页查询待办任务", description = "支持分页的待办任务列表查询")
    @SaCheckPermission("flow:task:pending")
    public Result<IPage<FlowTask>> pagePendingTasks(
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") int pageNum,
            @Parameter(description = "每页大小") @RequestParam(defaultValue = "10") int pageSize,
            @Parameter(description = "办理人") @RequestParam String assignee) {
        log.info("分页查询待办任务: pageNum={}, pageSize={}, assignee={}", pageNum, pageSize, assignee);
        assertUserIdMatch(assignee);
        IPage<FlowTask> page = flowTaskService.pagePendingTasks(pageNum, pageSize, assignee);
        return Result.success(page);
    }

    /**
     * 查询可拾取任务
     */
    @GetMapping("/claimable")
    @Operation(summary = "查询可拾取任务", description = "查询指定用户可拾取的任务列表")
    @SaCheckPermission("flow:task:claimable")
    public Result<List<FlowTask>> claimableTasks(
            @Parameter(description = "用户ID") @RequestParam String userId) {
        log.info("查询可拾取任务: userId={}", userId);
        assertUserIdMatch(userId);
        List<FlowTask> list = flowTaskService.claimableTasks(userId);
        return Result.success(list);
    }

    /**
     * 分页查询已办任务
     */
    @GetMapping("/completed/page")
    @Operation(summary = "分页查询已办任务", description = "支持分页的已办任务列表查询")
    @SaCheckPermission("flow:task:completed")
    public Result<IPage<FlowTask>> pageCompletedTasks(
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") int pageNum,
            @Parameter(description = "每页大小") @RequestParam(defaultValue = "10") int pageSize,
            @Parameter(description = "办理人") @RequestParam String assignee) {
        log.info("分页查询已办任务: pageNum={}, pageSize={}, assignee={}", pageNum, pageSize, assignee);
        assertUserIdMatch(assignee);
        IPage<FlowTask> page = flowTaskService.pageCompletedTasks(pageNum, pageSize, assignee);
        return Result.success(page);
    }

    /**
     * 查询已办任务
     */
    @GetMapping("/completed")
    @Operation(summary = "查询已办任务", description = "查询指定用户的已办任务列表")
    @SaCheckPermission("flow:task:completed")
    public Result<List<FlowTask>> completedTasks(
            @Parameter(description = "办理人") @RequestParam String assignee) {
        log.info("查询已办任务: assignee={}", assignee);
        assertUserIdMatch(assignee);
        List<FlowTask> list = flowTaskService.completedTasks(assignee);
        return Result.success(list);
    }

    /**
     * 查询流程实例的任务列表
     */
    @GetMapping("/instance/{flowInstanceId}")
    @Operation(summary = "查询实例任务列表", description = "查询指定流程实例的所有任务")
    @SaCheckPermission("flow:task:list")
    public Result<List<FlowTask>> instanceTasks(
            @Parameter(description = "流程实例ID") @PathVariable Long flowInstanceId) {
        log.info("查询实例任务列表: flowInstanceId={}", flowInstanceId);
        List<FlowTask> list = flowTaskService.instanceTasks(flowInstanceId);
        return Result.success(list);
    }

    /**
     * 拾取任务
     */
    @PostMapping("/{taskId}/claim")
    @Operation(summary = "拾取任务", description = "拾取一个候选任务")
    @SaCheckPermission("flow:task:claim")
    @OperationLog(module = "流程任务", operationType= "claim", description = "拾取任务")
    public Result<Void> claim(
            @Parameter(description = "Flowable任务ID") @PathVariable String taskId,
            @Parameter(description = "拾取人ID") @RequestParam String userId,
            @Parameter(description = "拾取人姓名") @RequestParam(required = false) String userName) {
        log.info("拾取任务: taskId={}, userId={}", taskId, userId);
        assertUserIdMatch(userId);
        flowTaskService.claimTask(taskId, userId, userName);
        return Result.success();
    }

    /**
     * 归还任务（取消拾取）
     */
    @PostMapping("/{taskId}/unclaim")
    @Operation(summary = "归还任务", description = "归还已拾取的任务")
    @SaCheckPermission("flow:task:unclaim")
    @OperationLog(module = "流程任务", operationType= "unclaim", description = "归还任务")
    public Result<Void> unclaim(
            @Parameter(description = "Flowable任务ID") @PathVariable String taskId,
            @Parameter(description = "当前用户ID") @RequestParam String userId) {
        log.info("归还任务: taskId={}, userId={}", taskId, userId);
        assertUserIdMatch(userId);
        flowTaskService.unclaimTask(taskId, userId);
        return Result.success();
    }

    /**
     * 完成任务（审批）
     */
    @PostMapping("/complete")
    @Operation(summary = "完成任务", description = "完成审批任务（同意/拒绝）")
    @SaCheckPermission("flow:task:complete")
    @OperationLog(module = "流程任务", operationType= "complete", description = "完成审批任务")
    public Result<Void> complete(
            @Validated @RequestBody CompleteTaskRequest request,
            @Parameter(description = "当前用户ID") @RequestParam String userId,
            @Parameter(description = "当前用户姓名") @RequestParam(required = false) String userName) {
        log.info("完成任务: taskId={}, action={}, userId={}", request.getTaskId(), request.getAction(), userId);
        assertUserIdMatch(userId);
        flowTaskService.completeTask(request, userId, userName);
        return Result.success();
    }

    /**
     * 转办任务
     */
    @PostMapping("/transfer")
    @Operation(summary = "转办任务", description = "将任务转办给其他人")
    @SaCheckPermission("flow:task:transfer")
    @OperationLog(module = "流程任务", operationType= "transfer", description = "转办任务")
    public Result<Void> transfer(
            @Validated @RequestBody TransferTaskRequest request,
            @Parameter(description = "当前用户ID") @RequestParam String userId,
            @Parameter(description = "当前用户姓名") @RequestParam(required = false) String userName) {
        log.info("转办任务: taskId={}, target={}", request.getTaskId(), request.getTargetAssignee());
        assertUserIdMatch(userId);
        flowTaskService.transferTask(request, userId, userName);
        return Result.success();
    }

    /**
     * 委派任务
     */
    @PostMapping("/{taskId}/delegate")
    @Operation(summary = "委派任务", description = "将任务委派给其他人处理")
    @SaCheckPermission("flow:task:delegate")
    @OperationLog(module = "流程任务", operationType= "delegate", description = "委派任务")
    public Result<Void> delegate(
            @Parameter(description = "Flowable任务ID") @PathVariable String taskId,
            @Parameter(description = "目标用户ID") @RequestParam String targetUserId,
            @Parameter(description = "当前用户ID") @RequestParam String userId,
            @Parameter(description = "当前用户姓名") @RequestParam(required = false) String userName) {
        log.info("委派任务: taskId={}, target={}", taskId, targetUserId);
        assertUserIdMatch(userId);
        flowTaskService.delegateTask(taskId, targetUserId, userId, userName);
        return Result.success();
    }

    /**
     * 驳回到指定节点
     */
    @PostMapping("/reject")
    @Operation(summary = "驳回到指定节点", description = "将任务驳回到流程中的指定节点")
    @SaCheckPermission("flow:task:reject")
    @OperationLog(module = "流程任务", operationType= "reject", description = "驳回到指定节点")
    public Result<Void> reject(
            @Validated @RequestBody RejectRequest request,
            @Parameter(description = "当前用户ID") @RequestParam String userId,
            @Parameter(description = "当前用户姓名") @RequestParam(required = false) String userName) {
        log.info("驳回到节点: taskId={}, targetNode={}", request.getTaskId(), request.getTargetNodeKey());
        assertUserIdMatch(userId);
        flowTaskService.rejectToNode(request, userId, userName);
        return Result.success();
    }

    /**
     * 加签（动态增加审批人）
     */
    @PostMapping("/addSign")
    @Operation(summary = "加签", description = "动态增加审批人（前加签/后加签/并行加签）")
    @SaCheckPermission("flow:task:addSign")
    @OperationLog(module = "流程任务", operationType= "addSign", description = "加签")
    public Result<Void> addSign(
            @Validated @RequestBody AddSignRequest request,
            @Parameter(description = "当前用户ID") @RequestParam String userId,
            @Parameter(description = "当前用户姓名") @RequestParam(required = false) String userName) {
        log.info("加签: taskId={}, signtype={}, users={}", request.getTaskId(), request.getSignType(), request.getUserIds());
        assertUserIdMatch(userId);
        flowTaskService.addSign(request, userId, userName);
        return Result.success();
    }

    /**
     * 抄送/知会
     */
    @PostMapping("/{taskId}/cc")
    @Operation(summary = "抄送/知会", description = "将当前任务抄送给指定用户")
    @SaCheckPermission("flow:task:cc")
    @OperationLog(module = "流程任务", operationType= "cc", description = "抄送/知会")
    public Result<Void> cc(
            @Parameter(description = "Flowable任务ID") @PathVariable String taskId,
            @Parameter(description = "抄送用户ID(逗号分隔)") @RequestParam String userIds,
            @Parameter(description = "发送人姓名") @RequestParam(required = false) String senderName) {
        log.info("抄送: taskId={}, userIds={}", taskId, userIds);
        flowTaskService.ccToUsers(taskId, userIds, senderName);
        return Result.success();
    }

    /**
     * 批量完成任务（PC端通用版）
     * 支持批量同意、拒绝、转办等操作
     */
    @PostMapping("/batchComplete")
    @Operation(
        summary = "批量完成任务",
        description = "批量审批任务，支持同意、拒绝、转办等操作。最多一次性处理50个任务。"
    )
    @SaCheckPermission("flow:task:complete")
    @OperationLog(module = "流程任务", operationType= "batchComplete", description = "批量完成任务")
    public Result<BatchOperationResult> batchComplete(
            @Validated @RequestBody BatchCompleteTaskRequest request,
            @Parameter(description = "当前用户ID", example = "1001") @RequestParam String userId,
            @Parameter(description = "当前用户姓名", example = "张三") @RequestParam(required = false) String userName) {
        log.info("批量完成任务: userId={}, action={}, taskCount={}", 
                userId, request.getAction(), request.getTaskIds().size());
        assertUserIdMatch(userId);
        
        // 限制批量操作数量
        if (request.getTaskIds().size() > 50) {
            throw new BusinessException("单次批量操作最多50个任务");
        }
        
        BatchOperationResult result = flowTaskService.batchCompleteTask(request, userId, userName);
        return Result.success(result);
    }
}