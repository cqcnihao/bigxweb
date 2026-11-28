package com.cqcnihao.bigx.flow.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cqcnihao.bigx.common.Result;
import com.cqcnihao.bigx.encrypt.annotation.SmEncrypt;
import com.cqcnihao.bigx.web.common.controller.BaseController;
import com.cqcnihao.bigx.web.common.annotation.OperationLog;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.flowable.engine.ManagementService;
import org.flowable.job.api.Job;
import org.flowable.job.api.JobNotFoundException;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Flowable 作业管理控制器（对齐 Flowable Admin 的 Jobs / Dead letter jobs）
 *
 * @author bigweb
 */
@Slf4j
@RestController
@RequestMapping("/flow/job")
@Tag(name = "流程作业管理", description = "Flowable 作业（定时器/异步任务/死信作业）的管理")
@SmEncrypt
@RequiredArgsConstructor
@SaCheckLogin
public class FlowJobController extends BaseController {

    private final ManagementService managementService;

    /**
     * 作业查询（type: waiting-等待作业 / deadletter-死信作业 / suspended-挂起作业）
     */
    @GetMapping("/list")
    @Operation(summary = "查询作业列表", description = "type: waiting-等待作业, deadletter-死信作业, suspended-挂起作业")
    @SaCheckPermission("flow:instance:list")
    public Result<List<Map<String, Object>>> list(
            @Parameter(description = "作业类型") @RequestParam(defaultValue = "waiting") String type) {
        List<Job> jobs = switch (type) {
            case "deadletter" -> managementService.createDeadLetterJobQuery().orderByJobCreateTime().asc().listPage(0, 500);
            case "suspended" -> managementService.createSuspendedJobQuery().orderByJobCreateTime().asc().listPage(0, 500);
            default -> managementService.createJobQuery().orderByJobCreateTime().asc().listPage(0, 500);
        };
        List<Map<String, Object>> result = new ArrayList<>();
        for (Job job : jobs) {
            Map<String, Object> m = new HashMap<>();
            m.put("id", job.getId());
            m.put("name", job.getElementName());
            m.put("jobType", job.getJobType());
            m.put("processInstanceId", job.getProcessInstanceId());
            m.put("processDefinitionId", job.getProcessDefinitionId());
            m.put("elementId", job.getElementId());
            m.put("retries", job.getRetries());
            m.put("exceptionMessage", job.getExceptionMessage());
            m.put("createTime", job.getCreateTime());
            m.put("tenantId", job.getTenantId());
            result.add(m);
        }
        return Result.success(result);
    }

    @GetMapping("/count")
    @Operation(summary = "作业数量统计", description = "返回 waiting/deadletter/suspended 三类作业数量")
    @SaCheckPermission("flow:instance:list")
    public Result<Map<String, Long>> count() {
        Map<String, Long> m = new HashMap<>();
        m.put("waiting", managementService.createJobQuery().count());
        m.put("deadletter", managementService.createDeadLetterJobQuery().count());
        m.put("suspended", managementService.createSuspendedJobQuery().count());
        return Result.success(m);
    }

    @PostMapping("/{id}/retry")
    @Operation(summary = "重试死信作业", description = "将死信作业移回可执行队列（重置重试次数为3）")
    @SaCheckPermission("flow:instance:list")
    @OperationLog(module = "流程作业", operationType = "retry", description = "重试死信作业")
    public Result<Void> retry(
            @Parameter(description = "作业ID") @PathVariable String id) {
        Job job = managementService.createDeadLetterJobQuery().jobId(id).singleResult();
        if (job == null) {
            throw new org.flowable.common.engine.api.FlowableIllegalArgumentException("死信作业不存在或不是死信作业: " + id);
        }
        managementService.moveDeadLetterJobToExecutableJob(id, 3);
        log.info("死信作业已移回可执行队列: jobId={}", id);
        return Result.success();
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "删除作业", description = "删除指定作业（仅限死信/挂起作业）")
    @SaCheckPermission("flow:instance:list")
    @OperationLog(module = "流程作业", operationType = "delete", description = "删除流程作业")
    public Result<Void> delete(
            @Parameter(description = "作业ID") @PathVariable String id) {
        try {
            managementService.deleteDeadLetterJob(id);
        } catch (JobNotFoundException e) {
            // 非死信作业则尝试挂起作业
            managementService.deleteSuspendedJob(id);
        }
        log.info("作业已删除: jobId={}", id);
        return Result.success();
    }
}
