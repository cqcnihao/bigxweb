package com.cqcnihao.bigx.quartz.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.cqcnihao.bigx.common.Result;
import com.cqcnihao.bigx.encrypt.annotation.SmEncrypt;
import com.cqcnihao.bigx.quartz.dto.TaskDTO;
import com.cqcnihao.bigx.quartz.dto.TaskVO;
import com.cqcnihao.bigx.quartz.service.ScheduledTaskService;
import com.cqcnihao.bigx.web.common.annotation.OperationLog;
import com.cqcnihao.bigx.web.common.controller.BaseController;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Slf4j
@Tag(name = "定时任务", description = "Quartz 定时任务管理")
@RestController
@RequestMapping("/quartz/job")
@RequiredArgsConstructor
@SaCheckLogin
@SmEncrypt
public class TaskController extends BaseController {

    private final ScheduledTaskService taskService;

    @Operation(summary = "分页查询任务", description = "jobName 模糊、status 精确可选过滤，按 id 倒序")
    @GetMapping("/page")
    @SaCheckPermission("quartz:job:list")
    public Result<IPage<TaskVO>> page(
            @Parameter(description = "页码") @RequestParam(value = "pageNum", defaultValue = "1") long pageNum,
            @Parameter(description = "每页大小") @RequestParam(value = "pageSize", defaultValue = "10") long pageSize,
            @Parameter(description = "任务名称（模糊）") @RequestParam(required = false) String jobName,
            @Parameter(description = "状态 0=暂停 1=运行中") @RequestParam(required = false) Integer status) {
        log.info("分页查询定时任务: pageNum={}, pageSize={}, jobName={}, status={}", pageNum, pageSize, jobName, status);
        return Result.success(taskService.page(pageNum, pageSize, jobName, status));
    }

    @Operation(summary = "根据 ID 查询任务")
    @GetMapping("/{id}")
    @SaCheckPermission("quartz:job:list")
    public Result<TaskVO> get(
            @Parameter(description = "任务ID") @PathVariable Long id) {
        log.info("查询定时任务详情: id={}", id);
        return Result.success(taskService.get(id));
    }

    @Operation(summary = "新增定时任务", description = "新增后 status=1 自动注册到 Quartz 调度器")
    @PostMapping
    @SaCheckPermission("quartz:job:create")
    @OperationLog(module = "定时任务", operationType = "create", description = "新增定时任务")
    public Result<TaskVO> create(@Valid @RequestBody TaskDTO dto) {
        log.info("新增定时任务: jobName={}, invokeTarget={}", dto.getJobName(), dto.getInvokeTarget());
        return Result.success(taskService.create(dto));
    }

    @Operation(summary = "编辑定时任务", description = "编辑时先取消旧调度再注册新调度")
    @PutMapping
    @SaCheckPermission("quartz:job:update")
    @OperationLog(module = "定时任务", operationType = "update", description = "编辑定时任务")
    public Result<TaskVO> update(@Valid @RequestBody TaskDTO dto) {
        log.info("编辑定时任务: id={}, jobName={}", dto.getId(), dto.getJobName());
        return Result.success(taskService.update(dto));
    }

    @Operation(summary = "删除定时任务", description = "同时清理关联的执行日志")
    @DeleteMapping("/{id}")
    @SaCheckPermission("quartz:job:delete")
    @OperationLog(module = "定时任务", operationType = "delete", description = "删除定时任务")
    public Result<Void> delete(
            @Parameter(description = "任务ID") @PathVariable Long id) {
        log.info("删除定时任务: id={}", id);
        taskService.delete(id);
        return Result.success();
    }

    @Operation(summary = "暂停定时任务")
    @PostMapping("/{id}/pause")
    @SaCheckPermission("quartz:job:pause")
    @OperationLog(module = "定时任务", operationType = "update", description = "暂停定时任务")
    public Result<Void> pause(
            @Parameter(description = "任务ID") @PathVariable Long id) {
        log.info("暂停定时任务: id={}", id);
        taskService.pause(id);
        return Result.success();
    }

    @Operation(summary = "恢复定时任务", description = "status 由 0→1，Quartz 重新注册/恢复触发")
    @PostMapping("/{id}/resume")
    @SaCheckPermission("quartz:job:resume")
    @OperationLog(module = "定时任务", operationType = "update", description = "恢复定时任务")
    public Result<Void> resume(
            @Parameter(description = "任务ID") @PathVariable Long id) {
        log.info("恢复定时任务: id={}", id);
        taskService.resume(id);
        return Result.success();
    }

    @Operation(summary = "手动触发执行一次")
    @PostMapping("/{id}/trigger")
    @SaCheckPermission("quartz:job:trigger")
    @OperationLog(module = "定时任务", operationType = "other", description = "手动触发定时任务")
    public Result<Void> trigger(
            @Parameter(description = "任务ID") @PathVariable Long id) {
        log.info("手动触发定时任务: id={}", id);
        taskService.trigger(id);
        return Result.success();
    }
}