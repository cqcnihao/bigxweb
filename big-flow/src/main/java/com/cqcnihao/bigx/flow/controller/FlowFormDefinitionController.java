package com.cqcnihao.bigx.flow.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.cqcnihao.bigx.common.Result;
import com.cqcnihao.bigx.encrypt.annotation.SmEncrypt;
import com.cqcnihao.bigx.web.common.controller.BaseController;
import com.cqcnihao.bigx.web.common.annotation.OperationLog;
import com.cqcnihao.bigx.flow.entity.FlowFormDefinition;
import com.cqcnihao.bigx.flow.service.FlowFormDefinitionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 流程表单设计器控制器
 * 
 * @author bigweb
 */
@Slf4j
@RestController
@RequestMapping("/flow/form")
@Tag(name = "流程表单设计器", description = "流程表单的创建、编辑、发布等操作")
@SmEncrypt
@RequiredArgsConstructor
@SaCheckLogin
public class FlowFormDefinitionController extends BaseController {
    private final FlowFormDefinitionService flowFormDefinitionService;

    @GetMapping("/list")
    @Operation(summary = "查询表单列表", description = "查询流程表单定义列表")
    @SaCheckPermission("flow:definition:list")
    public Result<List<FlowFormDefinition>> list(
            @Parameter(description = "表单名称") @RequestParam(required = false) String formName,
            @Parameter(description = "状态") @RequestParam(required = false) Integer status) {
        return Result.success(flowFormDefinitionService.listForms(formName, status));
    }

    @GetMapping("/page")
    @Operation(summary = "分页查询表单列表", description = "支持分页的流程表单查询")
    @SaCheckPermission("flow:definition:list")
    public Result<IPage<FlowFormDefinition>> page(
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") int pageNum,
            @Parameter(description = "每页大小") @RequestParam(defaultValue = "10") int pageSize,
            @Parameter(description = "表单名称") @RequestParam(required = false) String formName,
            @Parameter(description = "状态") @RequestParam(required = false) Integer status) {
        log.info("分页查询表单: pageNum={}, pageSize={}, formName={}", pageNum, pageSize, formName);
        IPage<FlowFormDefinition> page = flowFormDefinitionService.pageForms(pageNum, pageSize, formName, status);
        return Result.success(page);
    }

    @GetMapping("/{id}")
    @Operation(summary = "查询表单详情", description = "根据ID查询表单详情")
    @SaCheckPermission("flow:definition:list")
    public Result<FlowFormDefinition> getById(@PathVariable Long id) {
        return Result.success(flowFormDefinitionService.getById(id));
    }

    @GetMapping("/by-definition/{flowDefinitionId}")
    @Operation(summary = "根据流程定义查询表单", description = "根据流程定义ID查询关联的表单")
    @SaCheckPermission("flow:definition:list")
    public Result<FlowFormDefinition> getByFlowDefinitionId(
            @Parameter(description = "流程定义ID") @PathVariable Long flowDefinitionId) {
        return Result.success(flowFormDefinitionService.getByFlowDefinitionId(flowDefinitionId));
    }

    @PostMapping
    @Operation(summary = "创建表单", description = "创建新的流程表单定义")
    @SaCheckPermission("flow:form:create")
    @OperationLog(module = "流程表单", operationType= "create", description = "创建流程表单")
    public Result<FlowFormDefinition> create(@Validated @RequestBody FlowFormDefinition form) {
        log.info("创建表单: {}", form.getFormName());
        return Result.success(flowFormDefinitionService.createForm(form));
    }

    @PutMapping("/{id}")
    @Operation(summary = "更新表单", description = "更新流程表单定义")
    @SaCheckPermission("flow:form:update")
    @OperationLog(module = "流程表单", operationType= "update", description = "更新流程表单")
    public Result<FlowFormDefinition> update(
            @PathVariable Long id,
            @Validated @RequestBody FlowFormDefinition form) {
        log.info("更新表单: id={}", id);
        form.setId(id);
        return Result.success(flowFormDefinitionService.updateForm(form));
    }

    @PostMapping("/{id}/publish")
    @Operation(summary = "发布表单", description = "发布流程表单定义")
    @SaCheckPermission("flow:form:publish")
    @OperationLog(module = "流程表单", operationType= "publish", description = "发布流程表单")
    public Result<Void> publish(@PathVariable Long id) {
        log.info("发布表单: id={}", id);
        flowFormDefinitionService.publishForm(id);
        return Result.success();
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "删除表单", description = "删除流程表单定义")
    @SaCheckPermission("flow:form:delete")
    @OperationLog(module = "流程表单", operationType= "delete", description = "删除流程表单")
    public Result<Void> delete(@PathVariable Long id) {
        log.info("删除表单: id={}", id);
        flowFormDefinitionService.deleteForm(id);
        return Result.success();
    }
}
