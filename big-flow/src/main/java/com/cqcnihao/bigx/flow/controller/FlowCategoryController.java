package com.cqcnihao.bigx.flow.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cqcnihao.bigx.common.Result;
import com.cqcnihao.bigx.encrypt.annotation.SmEncrypt;
import com.cqcnihao.bigx.web.common.controller.BaseController;
import com.cqcnihao.bigx.web.common.annotation.OperationLog;
import com.cqcnihao.bigx.flow.entity.FlowCategory;
import com.cqcnihao.bigx.flow.service.FlowCategoryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 流程分类控制器
 * 
 * @author bigweb
 */
@Slf4j
@RestController
@RequestMapping("/flow/category")
@Tag(name = "流程分类管理", description = "流程分类的CRUD操作")
@SmEncrypt
@RequiredArgsConstructor
@SaCheckLogin
public class FlowCategoryController extends BaseController {
    private final FlowCategoryService flowCategoryService;

    @GetMapping("/list")
    @Operation(summary = "查询所有分类", description = "查询所有启用的流程分类")
    @SaCheckPermission("flow:definition:list")
    public Result<List<FlowCategory>> list() {
        log.info("查询所有分类");
        return Result.success(flowCategoryService.listEnabled());
    }

    @GetMapping("/all")
    @Operation(summary = "查询全部分类", description = "查询所有分类（包含禁用的）")
    @SaCheckPermission("flow:definition:list")
    public Result<List<FlowCategory>> all() {
        log.info("查询全部分类");
        return Result.success(flowCategoryService.list());
    }

    @GetMapping("/{id}")
    @Operation(summary = "查询分类详情", description = "根据ID查询分类详情")
    @SaCheckPermission("flow:definition:list")
    public Result<FlowCategory> getById(
            @Parameter(description = "分类ID") @PathVariable Long id) {
        return Result.success(flowCategoryService.getById(id));
    }

    @PostMapping
    @Operation(summary = "创建分类", description = "创建新的流程分类")
    @SaCheckPermission("flow:category:create")
    @OperationLog(module = "流程分类", operationType= "create", description = "创建流程分类")
    public Result<FlowCategory> create(@Validated @RequestBody FlowCategory category) {
        log.info("创建分类: {}", category);
        return Result.success(flowCategoryService.createCategory(category));
    }

    @PutMapping("/{id}")
    @Operation(summary = "更新分类", description = "更新流程分类信息")
    @SaCheckPermission("flow:category:update")
    @OperationLog(module = "流程分类", operationType= "update", description = "更新流程分类")
    public Result<FlowCategory> update(
            @PathVariable Long id,
            @Validated @RequestBody FlowCategory category) {
        log.info("更新分类: id={}", id);
        category.setId(id);
        return Result.success(flowCategoryService.updateCategory(category));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "删除分类", description = "删除流程分类")
    @SaCheckPermission("flow:category:delete")
    @OperationLog(module = "流程分类", operationType= "delete", description = "删除流程分类")
    public Result<Void> delete(
            @Parameter(description = "分类ID") @PathVariable Long id) {
        log.info("删除分类: id={}", id);
        flowCategoryService.deleteCategory(id);
        return Result.success();
    }

    @PutMapping("/{id}/status")
    @Operation(summary = "启用/禁用分类", description = "更新分类的启用状态")
    @SaCheckPermission("flow:category:update")
    @OperationLog(module = "流程分类", operationType= "updateStatus", description = "启用/禁用分类")
    public Result<Void> updateStatus(
            @PathVariable Long id,
            @Parameter(description = "状态：0-禁用，1-启用") @RequestParam Integer status) {
        log.info("更新分类状态: id={}, status={}", id, status);
        flowCategoryService.updateStatus(id, status);
        return Result.success();
    }
}
