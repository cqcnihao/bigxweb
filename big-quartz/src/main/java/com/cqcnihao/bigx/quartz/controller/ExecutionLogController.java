package com.cqcnihao.bigx.quartz.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.cqcnihao.bigx.common.Result;
import com.cqcnihao.bigx.encrypt.annotation.SmEncrypt;
import com.cqcnihao.bigx.quartz.dto.ExecutionLogVO;
import com.cqcnihao.bigx.quartz.service.ScheduledTaskService;
import com.cqcnihao.bigx.web.common.annotation.OperationLog;
import com.cqcnihao.bigx.web.common.controller.BaseController;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "定时任务执行日志", description = "定时任务执行审计日志")
@RestController
@RequestMapping("/quartz/log")
@RequiredArgsConstructor
@SaCheckLogin
@SmEncrypt
public class ExecutionLogController extends BaseController {

    private final ScheduledTaskService taskService;

    @Operation(summary = "分页查询执行日志", description = "taskId/status 精确，jobName 模糊，triggerType 精确")
    @GetMapping("/page")
    @SaCheckPermission("quartz:job:list")
    public Result<IPage<ExecutionLogVO>> page(
            @RequestParam(defaultValue = "1") long current,
            @RequestParam(defaultValue = "10") long size,
            @RequestParam(required = false) Long taskId,
            @RequestParam(required = false) Integer status,
            @RequestParam(required = false) String jobName,
            @RequestParam(required = false) String triggerType) {
        return Result.success(taskService.logPage(current, size, taskId, status, jobName, triggerType));
    }

    @Operation(summary = "批量删除执行日志")
    @DeleteMapping("/batch")
    @SaCheckPermission("quartz:job:delete")
    @OperationLog(module = "定时任务执行日志", operationType = "delete", description = "批量删除执行日志")
    public Result<Void> deleteBatch(@RequestBody List<Long> ids) {
        taskService.deleteLogs(ids);
        return Result.success();
    }
}