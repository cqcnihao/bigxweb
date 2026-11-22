package com.cqcnihao.bigx.flow.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.cqcnihao.bigx.common.Result;
import com.cqcnihao.bigx.encrypt.annotation.SmEncrypt;
import com.cqcnihao.bigx.web.common.controller.BaseController;
import com.cqcnihao.bigx.web.common.annotation.OperationLog;
import com.cqcnihao.bigx.flow.dto.BatchApproveRequest;
import com.cqcnihao.bigx.flow.dto.CompleteTaskRequest;
import com.cqcnihao.bigx.flow.dto.QuickApproveRequest;
import com.cqcnihao.bigx.flow.entity.FlowApproval;
import com.cqcnihao.bigx.flow.entity.FlowInstance;
import com.cqcnihao.bigx.flow.entity.FlowTask;
import com.cqcnihao.bigx.flow.service.FlowApprovalService;
import com.cqcnihao.bigx.flow.service.FlowInstanceService;
import com.cqcnihao.bigx.flow.service.FlowTaskService;
import com.cqcnihao.bigx.flow.vo.ProcessDiagramVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 移动端审批控制器
 * <p>
 * 为移动端APP提供简化的审批接口：
 * - 一键审批（同意/拒绝）
 * - 批量审批
 * - 我的待办数量（Badge角标）
 * - 移动端友好的任务列表格式
 * 
 * @author bigweb
 */
@Slf4j
@RestController
@RequestMapping("/flow/mobile")
@Tag(name = "移动端审批", description = "移动端专用审批接口，支持一键审批、批量审批等")
@SmEncrypt
@RequiredArgsConstructor
@SaCheckLogin
public class FlowMobileController extends BaseController {
    private final FlowTaskService flowTaskService;

    private final FlowInstanceService flowInstanceService;

    private final FlowApprovalService flowApprovalService;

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
     * 校验当前登录用户是否有权访问指定流程实例
     * （发起人或当前任务办理人）
     */
    private void assertInstanceAccess(Long instanceId) {
        if (instanceId == null) return;
        FlowInstance instance = flowInstanceService.getById(instanceId);
        if (instance == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "流程实例不存在");
        }
        String loginId = String.valueOf(StpUtil.getLoginIdDefaultNull());
        // 1. 流程发起人可访问
        if (instance.getStartUserId() != null
                && String.valueOf(instance.getStartUserId()).equals(loginId)) {
            return;
        }
        // 2. 当前任务办理人可访问
        List<FlowTask> tasks = flowTaskService.instanceTasks(instanceId);
        boolean isAssignee = tasks.stream()
                .anyMatch(t -> loginId.equals(String.valueOf(t.getAssignee())));
        if (isAssignee) return;
        throw new ResponseStatusException(HttpStatus.FORBIDDEN, "无权访问该流程实例");
    }

    // ==================== 移动端待办 ====================

    /**
     * 获取待办数量（用于APP角标显示）
     */
    @GetMapping("/badge")
    @Operation(summary = "待办数量", description = "获取当前用户的待办任务数量，用于APP角标显示")
    @SaCheckPermission("flow:task:pending")
    public Result<Map<String, Long>> getBadge(
            @Parameter(description = "用户ID") @RequestParam String userId) {
        log.info("获取待办数量: userId={}", userId);
        assertUserIdMatch(userId);

        // 使用 COUNT 查询代替全量加载
        long pendingCount = flowTaskService.count(
                new LambdaQueryWrapper<FlowTask>()
                        .eq(FlowTask::getAssignee, userId)
                        .in(FlowTask::getStatus, 1, 2));

        long claimableCount = flowTaskService.count(
                new LambdaQueryWrapper<FlowTask>()
                        .eq(FlowTask::getStatus, 1)
                        .like(FlowTask::getCandidateUsers, userId));

        Map<String, Long> badge = new HashMap<>();
        badge.put("pending", pendingCount);
        badge.put("claimable", claimableCount);
        badge.put("total", pendingCount + claimableCount);

        return Result.success(badge);
    }

    /**
     * 移动端待办列表（分页，带流程标题）
     */
    @GetMapping("/todo")
    @Operation(summary = "移动端待办列表", description = "分页获取待办任务，包含流程标题等移动端友好信息")
    @SaCheckPermission("flow:task:pending")
    public Result<Map<String, Object>> todoList(
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") int pageNum,
            @Parameter(description = "每页大小") @RequestParam(defaultValue = "10") int pageSize,
            @Parameter(description = "办理人") @RequestParam String assignee) {
        log.info("移动端待办列表: pageNum={}, pageSize={}, assignee={}", pageNum, pageSize, assignee);
        assertUserIdMatch(assignee);

        // 限制分页上限
        if (pageSize > 200) {
            pageSize = 200;
        }

        IPage<FlowTask> page = flowTaskService.pagePendingTasks(pageNum, pageSize, assignee);

        // 批量查询流程实例（避免 N+1）
        List<FlowTask> records = page.getRecords();
        List<Long> instanceIds = records.stream()
                .map(FlowTask::getFlowInstanceId)
                .distinct()
                .toList();
        Map<Long, FlowInstance> instanceMap = instanceIds.isEmpty()
                ? Map.of()
                : flowInstanceService.listByIds(instanceIds).stream()
                        .collect(java.util.stream.Collectors.toMap(FlowInstance::getId, i -> i));

        // 附加流程标题信息
        List<Map<String, Object>> enrichedTasks = new ArrayList<>();
        for (FlowTask task : records) {
            Map<String, Object> taskMap = new HashMap<>();
            taskMap.put("taskId", task.getTaskId());
            taskMap.put("taskName", task.getTaskName());
            taskMap.put("flowInstanceId", task.getFlowInstanceId());
            taskMap.put("assignee", task.getAssignee());
            taskMap.put("startTime", task.getStartTime());
            taskMap.put("status", task.getStatus());

            FlowInstance instance = instanceMap.get(task.getFlowInstanceId());
            if (instance != null) {
                taskMap.put("title", instance.getTitle());
                taskMap.put("businessKey", instance.getBusinessKey());
                taskMap.put("startUserId", instance.getStartUserId());
            }

            enrichedTasks.add(taskMap);
        }

        Map<String, Object> result = new HashMap<>();
        result.put("records", enrichedTasks);
        result.put("total", page.getTotal());
        result.put("pages", page.getPages());
        result.put("current", page.getCurrent());
        result.put("size", page.getSize());

        return Result.success(result);
    }

    // ==================== 一键审批 ====================

    /**
     * 一键同意
     */
    @PostMapping("/approve")
    @Operation(summary = "一键同意", description = "移动端一键同意审批（简化操作）")
    @SaCheckPermission("flow:task:complete")
    @OperationLog(module = "移动端审批", operationType= "approve", description = "一键同意")
    public Result<Void> quickApprove(
            @RequestBody @Validated QuickApproveRequest request) {
        log.info("一键同意: taskId={}, userId={}", request.getTaskId(), request.getUserId());
        assertUserIdMatch(String.valueOf(request.getUserId()));

        CompleteTaskRequest completeRequest = new CompleteTaskRequest();
        completeRequest.setTaskId(request.getTaskId());
        completeRequest.setAction("approve");
        completeRequest.setComment(request.getComment() != null ? request.getComment() : "同意");

        flowTaskService.completeTask(completeRequest, request.getUserId(), request.getUserName());
        return Result.success();
    }

    /**
     * 一键拒绝
     */
    @PostMapping("/reject")
    @Operation(summary = "一键拒绝", description = "移动端一键拒绝审批（简化操作）")
    @SaCheckPermission("flow:task:complete")
    @OperationLog(module = "移动端审批", operationType= "reject", description = "一键拒绝")
    public Result<Void> quickReject(
            @RequestBody @Validated QuickApproveRequest request) {
        log.info("一键拒绝: taskId={}, userId={}", request.getTaskId(), request.getUserId());
        assertUserIdMatch(String.valueOf(request.getUserId()));

        if (request.getComment() == null || request.getComment().isEmpty()) {
            return Result.fail("400", "拒绝时必须填写原因");
        }

        CompleteTaskRequest completeRequest = new CompleteTaskRequest();
        completeRequest.setTaskId(request.getTaskId());
        completeRequest.setAction("reject");
        completeRequest.setComment(request.getComment());

        flowTaskService.completeTask(completeRequest, request.getUserId(), request.getUserName());
        return Result.success();
    }

    /**
     * 批量同意
     */
    @PostMapping("/batch-approve")
    @Operation(summary = "批量同意", description = "移动端批量同意多个审批任务")
    @SaCheckPermission("flow:task:complete")
    @OperationLog(module = "移动端审批", operationType= "batchApprove", description = "批量同意")
    public Result<Map<String, Object>> batchApprove(
            @RequestBody @Validated BatchApproveRequest request) {
        log.info("批量同意: taskCount={}, userId={}", request.getTaskIds().size(), request.getUserId());
        assertUserIdMatch(String.valueOf(request.getUserId()));

        List<String> successList = new ArrayList<>();
        List<Map<String, String>> failList = new ArrayList<>();

        for (String taskId : request.getTaskIds()) {
            try {
                CompleteTaskRequest completeRequest = new CompleteTaskRequest();
                completeRequest.setTaskId(taskId);
                completeRequest.setAction("approve");
                completeRequest.setComment("批量同意");

                flowTaskService.completeTask(completeRequest, request.getUserId(), request.getUserName());
                successList.add(taskId);
            } catch (Exception e) {
                Map<String, String> fail = new HashMap<>();
                fail.put("taskId", taskId);
                fail.put("reason", e.getMessage());
                failList.add(fail);
            }
        }

        Map<String, Object> result = new HashMap<>();
        result.put("success", successList);
        result.put("fail", failList);
        result.put("totalCount", request.getTaskIds().size());
        result.put("successCount", successList.size());
        result.put("failCount", failList.size());

        return Result.success(result);
    }

    // ==================== 移动端流程详情 ====================

    /**
     * 移动端流程详情（含审批时间线）
     */
    @GetMapping("/detail/{instanceId}")
    @Operation(summary = "移动端流程详情", description = "获取流程详情及审批时间线，适合移动端展示")
    @SaCheckPermission("flow:instance:list")
    public Result<Map<String, Object>> flowDetail(
            @Parameter(description = "流程实例ID") @PathVariable Long instanceId) {
        log.info("移动端流程详情: instanceId={}", instanceId);
        assertInstanceAccess(instanceId);

        FlowInstance instance = flowInstanceService.getById(instanceId);
        if (instance == null) {
            return Result.fail("404", "流程实例不存在");
        }

        // 获取审批记录
        LambdaQueryWrapper<FlowApproval> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FlowApproval::getFlowInstanceId, instanceId)
                .orderByAsc(FlowApproval::getApprovalTime);
        List<FlowApproval> approvals = flowApprovalService.list(wrapper);

        // 获取当前待办任务
        List<FlowTask> currentTasks = flowTaskService.instanceTasks(instanceId);
        List<FlowTask> activeTasks = currentTasks.stream()
                .filter(t -> t.getStatus() == 1 || t.getStatus() == 2)
                .toList();

        Map<String, Object> detail = new HashMap<>();
        detail.put("instance", instance);
        detail.put("timeline", approvals);
        detail.put("currentTasks", activeTasks);
        detail.put("statusText", getStatusText(instance.getStatus()));

        return Result.success(detail);
    }

    /**
     * 获取流程图数据（移动端渲染用）
     */
    @GetMapping("/diagram/{instanceId}")
    @Operation(summary = "获取流程图", description = "获取流程图数据，供移动端渲染")
    @SaCheckPermission("flow:instance:diagram")
    public Result<ProcessDiagramVO> getDiagram(
            @Parameter(description = "流程实例ID") @PathVariable Long instanceId) {
        log.info("移动端获取流程图: instanceId={}", instanceId);
        assertInstanceAccess(instanceId);
        return Result.success(flowInstanceService.getProcessDiagram(instanceId));
    }

    // ==================== 内部工具 ====================

    private String getStatusText(Integer status) {
        if (status == null) return "未知";
        return switch (status) {
            case 0 -> "已完成";
            case 1 -> "进行中";
            case 2 -> "已挂起";
            case 3 -> "已终止";
            default -> "未知";
        };
    }

    // ==================== 请求DTO（已提取到 dto/ 包） ====================
}
