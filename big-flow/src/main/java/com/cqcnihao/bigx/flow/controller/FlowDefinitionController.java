package com.cqcnihao.bigx.flow.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.cqcnihao.bigx.common.Result;
import com.cqcnihao.bigx.encrypt.annotation.SmEncrypt;
import com.cqcnihao.bigx.web.common.controller.BaseController;
import com.cqcnihao.bigx.web.common.annotation.OperationLog;
import com.cqcnihao.bigx.flow.entity.FlowDefinition;
import com.cqcnihao.bigx.flow.service.FlowDefinitionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * 流程定义控制器
 * 
 * @author bigweb
 */
@Slf4j
@RestController
@RequestMapping("/flow/definition")
@Tag(name = "流程定义管理", description = "流程定义的CRUD操作")
@SmEncrypt
@RequiredArgsConstructor
@SaCheckLogin
public class FlowDefinitionController extends BaseController {
    private final FlowDefinitionService flowDefinitionService;

    /**
     * 查询流程定义列表
     */
    @GetMapping("/list")
    @Operation(summary = "查询流程定义列表", description = "根据条件查询流程定义")
    @SaCheckPermission("flow:definition:list")
    public Result<List<FlowDefinition>> list(
            @Parameter(description = "流程名称") @RequestParam(required = false) String flowName,
            @Parameter(description = "流程分类") @RequestParam(required = false) String category,
            @Parameter(description = "状态") @RequestParam(required = false) Integer status) {
        
        log.info("查询流程定义列表: flowName={}, category={}, status={}", flowName, category, status);
        List<FlowDefinition> list = flowDefinitionService.list(flowName, category, status);
        return Result.success(list);
    }

    /**
     * 分页查询流程定义列表
     */
    @GetMapping("/page")
    @Operation(summary = "分页查询流程定义", description = "支持分页的流程定义列表查询")
    @SaCheckPermission("flow:definition:list")
    public Result<IPage<FlowDefinition>> page(
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") int pageNum,
            @Parameter(description = "每页大小") @RequestParam(defaultValue = "10") int pageSize,
            @Parameter(description = "流程名称") @RequestParam(required = false) String flowName,
            @Parameter(description = "流程分类") @RequestParam(required = false) String category,
            @Parameter(description = "状态") @RequestParam(required = false) Integer status) {

        log.info("分页查询流程定义: pageNum={}, pageSize={}, flowName={}, category={}, status={}",
                pageNum, pageSize, flowName, category, status);
        IPage<FlowDefinition> page = flowDefinitionService.page(pageNum, pageSize, flowName, category, status);
        return Result.success(page);
    }

    /**
     * 根据ID查询流程定义详情
     */
    @GetMapping("/{id}")
    @Operation(summary = "查询流程定义详情", description = "根据ID查询流程定义详情")
    @SaCheckPermission("flow:definition:list")
    public Result<FlowDefinition> getById(
            @Parameter(description = "流程定义ID") @PathVariable Long id) {
        
        log.info("查询流程定义详情: id={}", id);
        FlowDefinition definition = flowDefinitionService.getById(id);
        return Result.success(definition);
    }

    /**
     * 创建流程定义
     */
    @PostMapping
    @Operation(summary = "创建流程定义", description = "创建新的流程定义")
    @SaCheckPermission("flow:definition:create")
    @OperationLog(module = "流程定义", operationType= "create", description = "创建流程定义")
    public Result<FlowDefinition> create(
            @Validated @RequestBody FlowDefinition definition) {
        
        log.info("创建流程定义: {}", definition);
        // 从登录上下文填充创建人审计字段
        Object loginId = StpUtil.getLoginIdDefaultNull();
        if (loginId != null) {
            try {
                definition.setCreateBy(Long.valueOf(String.valueOf(loginId)));
            } catch (NumberFormatException ignored) {
                // loginId 非数字时忽略
            }
            Object userName = StpUtil.getSession().get("userName");
            if (userName != null) {
                definition.setCreateByName(String.valueOf(userName));
            }
        }
        FlowDefinition created = flowDefinitionService.create(definition);
        return Result.success(created);
    }

    /**
     * 更新流程定义
     */
    @PutMapping("/{id}")
    @Operation(summary = "更新流程定义", description = "更新流程定义信息")
    @SaCheckPermission("flow:definition:update")
    @OperationLog(module = "流程定义", operationType= "update", description = "更新流程定义")
    public Result<FlowDefinition> update(
            @Parameter(description = "流程定义ID") @PathVariable Long id,
            @Validated @RequestBody FlowDefinition definition) {
        
        log.info("更新流程定义: id={}, definition={}", id, definition);
        definition.setId(id);
        // 从登录上下文填充更新人审计字段
        Object loginId = StpUtil.getLoginIdDefaultNull();
        if (loginId != null) {
            try {
                definition.setUpdateBy(Long.valueOf(String.valueOf(loginId)));
            } catch (NumberFormatException ignored) {
                // loginId 非数字时忽略
            }
            Object userName = StpUtil.getSession().get("userName");
            if (userName != null) {
                definition.setUpdateByName(String.valueOf(userName));
            }
        }
        FlowDefinition updated = flowDefinitionService.update(definition);
        return Result.success(updated);
    }

    /**
     * 删除流程定义
     */
    @DeleteMapping("/{id}")
    @Operation(summary = "删除流程定义", description = "删除流程定义")
    @SaCheckPermission("flow:definition:delete")
    @OperationLog(module = "流程定义", operationType= "delete", description = "删除流程定义")
    public Result<Void> delete(
            @Parameter(description = "流程定义ID") @PathVariable Long id) {
        
        log.info("删除流程定义: id={}", id);
        flowDefinitionService.delete(id);
        return Result.success();
    }

    /**
     * 批量删除流程定义
     */
    @DeleteMapping("/batch")
    @Operation(summary = "批量删除流程定义", description = "批量删除多个流程定义（已发布的需先停用）")
    @SaCheckPermission("flow:definition:delete")
    @OperationLog(module = "流程定义", operationType= "batchDelete", description = "批量删除流程定义")
    public Result<Integer> batchDelete(
            @Parameter(description = "流程定义ID列表") @RequestBody List<Long> ids) {
        log.info("批量删除流程定义: ids={}", ids);
        int count = flowDefinitionService.batchDelete(ids);
        return Result.success(count);
    }

    /**
     * 发布流程定义
     */
    @PostMapping("/{id}/publish")
    @Operation(summary = "发布流程定义", description = "发布流程定义，使其可用")
    @SaCheckPermission("flow:definition:publish")
    @OperationLog(module = "流程定义", operationType= "publish", description = "发布流程定义")
    public Result<Void> publish(
            @Parameter(description = "流程定义ID") @PathVariable Long id) {
        
        log.info("发布流程定义: id={}", id);
        flowDefinitionService.publish(id);
        return Result.success();
    }

    /**
     * 停用流程定义
     */
    @PostMapping("/{id}/suspend")
    @Operation(summary = "停用流程定义", description = "停用流程定义，新流程实例将无法启动")
    @SaCheckPermission("flow:definition:suspend")
    @OperationLog(module = "流程定义", operationType= "suspend", description = "停用流程定义")
    public Result<Void> suspend(
            @Parameter(description = "流程定义ID") @PathVariable Long id) {
        
        log.info("停用流程定义: id={}", id);
        flowDefinitionService.suspend(id);
        return Result.success();
    }

    /**
     * 恢复（重新启用）流程定义
     */
    @PostMapping("/{id}/resume")
    @Operation(summary = "恢复流程定义", description = "恢复已停用的流程定义，使其可再次使用")
    @SaCheckPermission("flow:definition:resume")
    @OperationLog(module = "流程定义", operationType= "resume", description = "恢复流程定义")
    public Result<Void> resume(
            @Parameter(description = "流程定义ID") @PathVariable Long id) {
        
        log.info("恢复流程定义: id={}", id);
        flowDefinitionService.resume(id);
        return Result.success();
    }

    /**
     * 上传BPMN流程定义文件
     */
    @PostMapping("/upload")
    @Operation(summary = "上传BPMN文件", description = "上传BPMN流程定义文件")
    @SaCheckPermission("flow:definition:create")
    @OperationLog(module = "流程定义", operationType= "uploadBpmn", description = "上传BPMN流程定义文件")
    public Result<String> uploadBpmn(
            @Parameter(description = "BPMN文件") @RequestParam("file") MultipartFile file) {
        
        log.info("上传BPMN文件: {}", file.getOriginalFilename());
        String filePath = flowDefinitionService.uploadBpmnFile(file);
        return Result.success(filePath);
    }

    /**
     * 克隆流程定义
     */
    @PostMapping("/{id}/clone")
    @Operation(summary = "克隆流程定义", description = "复制已有流程定义为新草稿")
    @SaCheckPermission("flow:definition:create")
    @OperationLog(module = "流程定义", operationType= "clone", description = "克隆流程定义")
    public Result<FlowDefinition> clone(
            @Parameter(description = "源流程定义ID") @PathVariable Long id,
            @Parameter(description = "新流程名称") @RequestParam String newFlowName,
            @Parameter(description = "新流程编码") @RequestParam String newFlowCode) {
        log.info("克隆流程定义: id={}, newFlowName={}, newFlowCode={}", id, newFlowName, newFlowCode);
        FlowDefinition cloned = flowDefinitionService.clone(id, newFlowName, newFlowCode);
        return Result.success(cloned);
    }
}
