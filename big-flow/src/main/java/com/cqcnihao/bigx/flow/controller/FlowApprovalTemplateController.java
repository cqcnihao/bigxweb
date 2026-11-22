package com.cqcnihao.bigx.flow.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.cqcnihao.bigx.common.Result;
import com.cqcnihao.bigx.encrypt.annotation.SmEncrypt;
import com.cqcnihao.bigx.web.common.controller.BaseController;
import com.cqcnihao.bigx.web.common.annotation.OperationLog;
import com.cqcnihao.bigx.flow.entity.FlowApprovalTemplate;
import com.cqcnihao.bigx.flow.service.FlowApprovalTemplateService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 审批意见模板控制器
 *
 * @author bigweb
 */
@Slf4j
@RestController
@RequestMapping("/flow/approval-template")
@Tag(name = "审批意见模板", description = "审批意见模板的 CRUD 操作")
@SmEncrypt
@RequiredArgsConstructor
@SaCheckLogin
public class FlowApprovalTemplateController extends BaseController {
    private final FlowApprovalTemplateService flowApprovalTemplateService;

    @GetMapping("/page")
    @Operation(summary = "分页查询模板", description = "分页查询审批意见模板")
    @SaCheckPermission("flow:template:list")
    public Result<IPage<FlowApprovalTemplate>> page(
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") int pageNum,
            @Parameter(description = "每页大小") @RequestParam(defaultValue = "10") int pageSize,
            @Parameter(description = "模板名称") @RequestParam(required = false) String templateName,
            @Parameter(description = "分类") @RequestParam(required = false) String category) {
        log.info("分页查询审批模板: pageNum={}, pageSize={}, templateName={}, category={}", pageNum, pageSize, templateName, category);
        IPage<FlowApprovalTemplate> page = flowApprovalTemplateService.pageTemplates(pageNum, pageSize, templateName, category);
        return Result.success(page);
    }

    @GetMapping("/list")
    @Operation(summary = "按分类查询模板", description = "根据分类和节点Key查询模板列表")
    @SaCheckPermission("flow:template:list")
    public Result<List<FlowApprovalTemplate>> list(
            @Parameter(description = "分类") @RequestParam(required = false) String category,
            @Parameter(description = "节点Key") @RequestParam(required = false) String taskKey) {
        log.info("查询审批模板列表: category={}, taskKey={}", category, taskKey);
        List<FlowApprovalTemplate> list = flowApprovalTemplateService.listByCategory(category, taskKey);
        return Result.success(list);
    }

    @GetMapping("/{id}")
    @Operation(summary = "查询模板详情", description = "根据ID查询模板详情")
    @SaCheckPermission("flow:template:list")
    public Result<FlowApprovalTemplate> getById(
            @Parameter(description = "模板ID") @PathVariable Long id) {
        log.info("查询审批模板详情: id={}", id);
        FlowApprovalTemplate template = flowApprovalTemplateService.getById(id);
        return Result.success(template);
    }

    @PostMapping
    @Operation(summary = "创建模板", description = "创建审批意见模板")
    @SaCheckPermission("flow:template:create")
    @OperationLog(module = "审批模板", operationType= "create", description = "创建审批意见模板")
    public Result<FlowApprovalTemplate> create(
            @Validated @RequestBody FlowApprovalTemplate template) {
        log.info("创建审批模板: {}", template.getTemplateName());
        FlowApprovalTemplate created = flowApprovalTemplateService.createTemplate(template);
        return Result.success(created);
    }

    @PutMapping("/{id}")
    @Operation(summary = "更新模板", description = "更新审批意见模板")
    @SaCheckPermission("flow:template:update")
    @OperationLog(module = "审批模板", operationType= "update", description = "更新审批意见模板")
    public Result<FlowApprovalTemplate> update(
            @Parameter(description = "模板ID") @PathVariable Long id,
            @Validated @RequestBody FlowApprovalTemplate template) {
        log.info("更新审批模板: id={}", id);
        template.setId(id);
        FlowApprovalTemplate updated = flowApprovalTemplateService.updateTemplate(template);
        return Result.success(updated);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "删除模板", description = "删除审批意见模板")
    @SaCheckPermission("flow:template:delete")
    @OperationLog(module = "审批模板", operationType= "delete", description = "删除审批意见模板")
    public Result<Void> delete(
            @Parameter(description = "模板ID") @PathVariable Long id) {
        log.info("删除审批模板: id={}", id);
        flowApprovalTemplateService.deleteTemplate(id);
        return Result.success();
    }
}
