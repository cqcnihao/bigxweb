package com.cqcnihao.bigx.flow.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.cqcnihao.bigx.common.Result;
import com.cqcnihao.bigx.encrypt.annotation.SmEncrypt;
import com.cqcnihao.bigx.web.common.controller.BaseController;
import com.cqcnihao.bigx.web.common.annotation.OperationLog;
import com.cqcnihao.bigx.flow.dto.StartProcessRequest;
import com.cqcnihao.bigx.flow.entity.FlowApproval;
import com.cqcnihao.bigx.flow.entity.FlowInstance;
import com.cqcnihao.bigx.flow.service.FlowInstanceService;
import com.cqcnihao.bigx.flow.vo.ProcessDiagramVO;
import jakarta.servlet.http.HttpServletResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 流程实例控制器
 * 
 * @author bigweb
 */
@Slf4j
@RestController
@RequestMapping("/flow/instance")
@Tag(name = "流程实例管理", description = "流程实例的启动、查询、终止等操作")
@SmEncrypt
@RequiredArgsConstructor
@SaCheckLogin
public class FlowInstanceController extends BaseController {
    private final FlowInstanceService flowInstanceService;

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
     * 校验当前登录用户是否为指定流程实例的发起人，防止越权操作
     */
    private void assertInstanceOwner(Long instanceId) {
        FlowInstance instance = flowInstanceService.getById(instanceId);
        if (instance == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "流程实例不存在");
        }
        String loginId = String.valueOf(StpUtil.getLoginIdDefaultNull());
        if (instance.getStartUserId() != null
                && !String.valueOf(instance.getStartUserId()).equals(loginId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "不允许操作他人发起的流程实例");
        }
    }

    /**
     * 启动流程实例
     */
    @PostMapping("/start")
    @Operation(summary = "启动流程实例", description = "根据流程定义启动一个新的流程实例")
    @SaCheckPermission("flow:instance:start")
    @OperationLog(module = "流程实例", operationType= "start", description = "启动流程实例")
    public Result<FlowInstance> start(
            @Validated @RequestBody StartProcessRequest request) {
        log.info("启动流程实例: {}", request);
        // 校验/自动填充 startUserId
        Object loginId = StpUtil.getLoginIdDefaultNull();
        if (loginId != null) {
            String loginIdStr = String.valueOf(loginId);
            if (request.getStartUserId() != null) {
                // 如果指定了 startUserId，必须与登录身份一致
                if (!String.valueOf(request.getStartUserId()).equals(loginIdStr)) {
                    throw new ResponseStatusException(HttpStatus.FORBIDDEN, "不允许以其他用户身份发起流程");
                }
            } else {
                // 未指定时自动填充
                try {
                    request.setStartUserId(Long.valueOf(loginIdStr));
                } catch (NumberFormatException ignored) {
                    // loginId 非数字时忽略
                }
            }
            if (request.getStartUserName() == null) {
                Object userName = StpUtil.getSession().get("userName");
                if (userName != null) {
                    request.setStartUserName(String.valueOf(userName));
                }
            }
        }
        FlowInstance instance = flowInstanceService.startProcess(request);
        return Result.success(instance);
    }

    /**
     * 查询流程实例列表
     */
    @GetMapping("/list")
    @Operation(summary = "查询流程实例列表", description = "根据条件查询流程实例")
    @SaCheckPermission("flow:instance:list")
    public Result<List<FlowInstance>> list(
            @Parameter(description = "流程定义ID") @RequestParam(required = false) Long flowDefinitionId,
            @Parameter(description = "状态") @RequestParam(required = false) Integer status,
            @Parameter(description = "发起人ID") @RequestParam(required = false) Long startUserId) {
        log.info("查询流程实例列表: flowDefinitionId={}, status={}, startUserId={}",
                flowDefinitionId, status, startUserId);
        List<FlowInstance> list = flowInstanceService.listInstances(flowDefinitionId, status, startUserId);
        return Result.success(list);
    }

    /**
     * 分页查询流程实例列表
     */
    @GetMapping("/page")
    @Operation(summary = "分页查询流程实例", description = "支持分页的流程实例列表查询")
    @SaCheckPermission("flow:instance:list")
    public Result<IPage<FlowInstance>> page(
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") int pageNum,
            @Parameter(description = "每页大小") @RequestParam(defaultValue = "10") int pageSize,
            @Parameter(description = "流程定义ID") @RequestParam(required = false) Long flowDefinitionId,
            @Parameter(description = "状态") @RequestParam(required = false) Integer status,
            @Parameter(description = "发起人ID") @RequestParam(required = false) Long startUserId) {
        log.info("分页查询流程实例: pageNum={}, pageSize={}, flowDefinitionId={}, status={}, startUserId={}",
                pageNum, pageSize, flowDefinitionId, status, startUserId);
        IPage<FlowInstance> page = flowInstanceService.pageInstances(pageNum, pageSize, flowDefinitionId, status, startUserId);
        return Result.success(page);
    }

    /**
     * 查询我的流程实例
     */
    @GetMapping("/my")
    @Operation(summary = "查询我的流程实例", description = "查询当前用户发起的流程实例")
    @SaCheckPermission("flow:instance:my")
    public Result<List<FlowInstance>> myInstances(
            @Parameter(description = "用户ID") @RequestParam Long userId,
            @Parameter(description = "状态") @RequestParam(required = false) Integer status) {
        log.info("查询我的流程实例: userId={}, status={}", userId, status);
        assertUserIdMatch(String.valueOf(userId));
        List<FlowInstance> list = flowInstanceService.myInstances(userId, status);
        return Result.success(list);
    }

    /**
     * 分页查询我的流程实例
     */
    @GetMapping("/my/page")
    @Operation(summary = "分页查询我的流程", description = "分页查询当前用户发起的流程实例")
    @SaCheckPermission("flow:instance:my")
    public Result<IPage<FlowInstance>> myInstancesPage(
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") int pageNum,
            @Parameter(description = "每页大小") @RequestParam(defaultValue = "10") int pageSize,
            @Parameter(description = "用户ID") @RequestParam Long userId,
            @Parameter(description = "状态") @RequestParam(required = false) Integer status) {
        log.info("分页查询我的流程: pageNum={}, pageSize={}, userId={}, status={}", pageNum, pageSize, userId, status);
        assertUserIdMatch(String.valueOf(userId));
        IPage<FlowInstance> page = flowInstanceService.pageInstances(pageNum, pageSize, null, status, userId);
        return Result.success(page);
    }

    /**
     * 分页查询流程实例（支持时间范围）
     */
    @GetMapping("/page/time")
    @Operation(summary = "分页查询实例（时间范围）", description = "支持时间范围的流程实例分页查询")
    @SaCheckPermission("flow:instance:list")
    public Result<IPage<FlowInstance>> pageByTimeRange(
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") int pageNum,
            @Parameter(description = "每页大小") @RequestParam(defaultValue = "10") int pageSize,
            @Parameter(description = "流程定义ID") @RequestParam(required = false) Long flowDefinitionId,
            @Parameter(description = "状态") @RequestParam(required = false) Integer status,
            @Parameter(description = "发起人ID") @RequestParam(required = false) Long startUserId,
            @Parameter(description = "开始时间起") @RequestParam(required = false) String startTimeFrom,
            @Parameter(description = "开始时间止") @RequestParam(required = false) String startTimeTo) {
        log.info("分页查询实例(时间范围): pageNum={}, pageSize={}, from={}, to={}", pageNum, pageSize, startTimeFrom, startTimeTo);
        LocalDateTime from = parseDateTime(startTimeFrom);
        LocalDateTime to = parseDateTime(startTimeTo);
        IPage<FlowInstance> page = flowInstanceService.pageInstances(pageNum, pageSize, flowDefinitionId, status, startUserId, from, to);
        return Result.success(page);
    }

    private LocalDateTime parseDateTime(String s) {
        if (s == null || s.isBlank()) return null;
        return LocalDateTime.parse(s.replace(" ", "T"));
    }

    /**
     * 全局搜索流程实例
     */
    @GetMapping("/search")
    @Operation(summary = "全局搜索流程实例", description = "按标题、业务主键、发起人姓名模糊搜索")
    @SaCheckPermission("flow:instance:list")
    public Result<IPage<FlowInstance>> search(
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") int pageNum,
            @Parameter(description = "每页大小") @RequestParam(defaultValue = "10") int pageSize,
            @Parameter(description = "关键词") @RequestParam(required = false) String keyword,
            @Parameter(description = "状态") @RequestParam(required = false) Integer status) {
        log.info("全局搜索流程实例: keyword={}, status={}", keyword, status);
        IPage<FlowInstance> page = flowInstanceService.searchInstances(pageNum, pageSize, keyword, status);
        return Result.success(page);
    }

    /**
     * 查询流程实例详情
     */
    @GetMapping("/{id}")
    @Operation(summary = "查询流程实例详情", description = "根据ID查询流程实例详情")
    @SaCheckPermission("flow:instance:list")
    public Result<FlowInstance> getById(
            @Parameter(description = "流程实例ID") @PathVariable Long id) {
        log.info("查询流程实例详情: id={}", id);
        FlowInstance instance = flowInstanceService.getById(id);
        return Result.success(instance);
    }

    /**
     * 终止流程实例
     */
    @PostMapping("/{id}/terminate")
    @Operation(summary = "终止流程实例", description = "终止进行中的流程实例")
    @SaCheckPermission("flow:instance:terminate")
    @OperationLog(module = "流程实例", operationType= "terminate", description = "终止流程实例")
    public Result<Void> terminate(
            @Parameter(description = "流程实例ID") @PathVariable Long id,
            @Parameter(description = "终止原因") @RequestParam(required = false) String reason) {
        log.info("终止流程实例: id={}, reason={}", id, reason);
        assertInstanceOwner(id);
        flowInstanceService.terminate(id, reason);
        return Result.success();
    }

    /**
     * 挂起流程实例
     */
    @PostMapping("/{id}/suspend")
    @Operation(summary = "挂起流程实例", description = "挂起进行中的流程实例")
    @SaCheckPermission("flow:instance:suspend")
    @OperationLog(module = "流程实例", operationType= "suspend", description = "挂起流程实例")
    public Result<Void> suspend(
            @Parameter(description = "流程实例ID") @PathVariable Long id) {
        log.info("挂起流程实例: id={}", id);
        assertInstanceOwner(id);
        flowInstanceService.suspend(id);
        return Result.success();
    }

    /**
     * 恢复流程实例
     */
    @PostMapping("/{id}/resume")
    @Operation(summary = "恢复流程实例", description = "恢复已挂起的流程实例")
    @SaCheckPermission("flow:instance:resume")
    @OperationLog(module = "流程实例", operationType= "resume", description = "恢复流程实例")
    public Result<Void> resume(
            @Parameter(description = "流程实例ID") @PathVariable Long id) {
        log.info("恢复流程实例: id={}", id);
        assertInstanceOwner(id);
        flowInstanceService.resume(id);
        return Result.success();
    }

    /**
     * 获取流程图（流程图可视化）
     */
    @GetMapping("/{id}/diagram")
    @Operation(summary = "获取流程图", description = "获取流程实例的流程图数据，包含当前节点高亮信息")
    @SaCheckPermission("flow:instance:diagram")
    public Result<ProcessDiagramVO> getDiagram(
            @Parameter(description = "流程实例ID") @PathVariable Long id) {
        log.info("获取流程图: id={}", id);
        ProcessDiagramVO diagram = flowInstanceService.getProcessDiagram(id);
        return Result.success(diagram);
    }

    /**
     * 获取审批记录
     */
    @GetMapping("/{id}/approvals")
    @Operation(summary = "获取审批记录", description = "获取流程实例的审批历史记录")
    @SaCheckPermission("flow:instance:approvals")
    public Result<List<FlowApproval>> getApprovalHistory(
            @Parameter(description = "流程实例ID") @PathVariable Long id) {
        log.info("获取审批记录: id={}", id);
        List<FlowApproval> approvals = flowInstanceService.getApprovalHistory(id);
        return Result.success(approvals);
    }

    /**
     * 导出审批记录为CSV
     */
    @GetMapping("/{id}/approvals/export")
    @Operation(summary = "导出审批记录", description = "将审批记录导出为 CSV 文件")
    @SaCheckPermission("flow:instance:approvals")
    @OperationLog(module = "流程实例", operationType= "export", description = "导出审批记录")
    public void exportApprovalHistory(
            @Parameter(description = "流程实例ID") @PathVariable Long id,
            HttpServletResponse response) {
        log.info("导出审批记录: id={}", id);
        List<FlowApproval> approvals = flowInstanceService.getApprovalHistory(id);

        response.setContentType("text/csv; charset=UTF-8");
        response.setHeader("Content-Disposition", "attachment; filename=approvals_" + id + ".csv");

        StringBuilder sb = new StringBuilder("\uFEFF"); // BOM for Excel 兼容
        sb.append("任务名称,办理人,办理人姓名,操作,审批意见,审批时间,耗时(毫秒)\n");
        for (FlowApproval a : approvals) {
            sb.append(String.format("\"%s\",\"%s\",\"%s\",\"%s\",\"%s\",\"%s\",%d\n",
                    esc(a.getTaskName()), esc(a.getAssignee()), esc(a.getAssigneeName()),
                    esc(a.getAction()), esc(a.getComment()),
                    a.getApprovalTime() != null ? a.getApprovalTime().toString() : "",
                    a.getDuration() != null ? a.getDuration() : 0L));
        }

        try {
            response.getOutputStream().write(sb.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
        } catch (Exception e) {
            log.error("导出审批记录失败: id={}", id, e);
        }
    }

    private String esc(String s) {
        return s != null ? s.replace("\"", "\"\"") : "";
    }

    /**
     * 催办流程实例
     */
    @PostMapping("/{id}/urge")
    @Operation(summary = "催办流程", description = "向当前待办任务的办理人发送催办通知")
    @SaCheckPermission("flow:instance:urge")
    @OperationLog(module = "流程实例", operationType= "urge", description = "催办流程实例")
    public Result<Void> urge(
            @Parameter(description = "流程实例ID") @PathVariable Long id,
            @Parameter(description = "催办人ID") @RequestParam String urgerId,
            @Parameter(description = "催办人姓名") @RequestParam(required = false) String urgerName,
            @Parameter(description = "催办留言") @RequestParam(required = false) String message) {
        log.info("催办流程: id={}, urgerId={}", id, urgerId);
        assertUserIdMatch(urgerId);
        flowInstanceService.urge(id, urgerId, urgerName, message);
        return Result.success();
    }

    /**
     * 撤回流程实例（仅限未审批的流程）
     */
    @PostMapping("/{id}/withdraw")
    @Operation(summary = "撤回流程", description = "撤回流程实例（仅限未被审批过的流程）")
    @SaCheckPermission("flow:instance:withdraw")
    @OperationLog(module = "流程实例", operationType= "withdraw", description = "撤回流程实例")
    public Result<Void> withdraw(
            @Parameter(description = "流程实例ID") @PathVariable Long id,
            @Parameter(description = "操作人ID") @RequestParam String userId,
            @Parameter(description = "撤回原因") @RequestParam(required = false) String reason) {
        log.info("撤回流程: id={}, userId={}", id, userId);
        assertUserIdMatch(userId);
        flowInstanceService.withdraw(id, userId, reason);
        return Result.success();
    }
}
