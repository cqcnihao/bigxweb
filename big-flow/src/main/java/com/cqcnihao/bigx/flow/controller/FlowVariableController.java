package com.cqcnihao.bigx.flow.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cqcnihao.bigx.common.Result;
import com.cqcnihao.bigx.encrypt.annotation.SmEncrypt;
import com.cqcnihao.bigx.web.common.controller.BaseController;
import com.cqcnihao.bigx.flow.service.FlowVariableService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 流程变量管理控制器
 * 
 * @author bigweb
 */
@Slf4j
@RestController
@RequestMapping("/flow/variable")
@Tag(name = "流程变量管理", description = "流程变量的查询、设置和删除")
@SmEncrypt
@RequiredArgsConstructor
@SaCheckLogin
public class FlowVariableController extends BaseController {
    private final FlowVariableService flowVariableService;

    /**
     * 获取流程实例的所有变量
     */
    @GetMapping("/{instanceId}")
    @Operation(summary = "获取流程实例的所有变量")
    @SaCheckPermission("flow:variable:list")
    public Result<Map<String, Object>> getVariables(
            @Parameter(description = "流程实例ID") @PathVariable Long instanceId) {
        Map<String, Object> variables = flowVariableService.getVariables(instanceId);
        return Result.success(variables);
    }

    /**
     * 获取流程实例的指定变量
     */
    @GetMapping("/{instanceId}/{variableName}")
    @Operation(summary = "获取流程实例的指定变量")
    @SaCheckPermission("flow:variable:list")
    public Result<Object> getVariable(
            @Parameter(description = "流程实例ID") @PathVariable Long instanceId,
            @Parameter(description = "变量名") @PathVariable String variableName) {
        Object value = flowVariableService.getVariable(instanceId, variableName);
        return Result.success(value);
    }

    /**
     * 设置流程实例变量
     */
    @PostMapping("/{instanceId}")
    @Operation(summary = "设置流程实例变量")
    @SaCheckPermission("flow:variable:set")
    public Result<Void> setVariable(
            @Parameter(description = "流程实例ID") @PathVariable Long instanceId,
            @Parameter(description = "变量名") @RequestParam String variableName,
            @RequestBody Object variableValue) {
        flowVariableService.setVariable(instanceId, variableName, variableValue);
        return Result.success();
    }

    /**
     * 批量设置流程实例变量
     */
    @PostMapping("/{instanceId}/batch")
    @Operation(summary = "批量设置流程实例变量")
    @SaCheckPermission("flow:variable:set")
    public Result<Void> setVariables(
            @Parameter(description = "流程实例ID") @PathVariable Long instanceId,
            @RequestBody Map<String, Object> variables) {
        flowVariableService.setVariables(instanceId, variables);
        return Result.success();
    }

    /**
     * 删除流程实例变量
     */
    @DeleteMapping("/{instanceId}/{variableName}")
    @Operation(summary = "删除流程实例变量")
    @SaCheckPermission("flow:variable:delete")
    public Result<Void> removeVariable(
            @Parameter(description = "流程实例ID") @PathVariable Long instanceId,
            @Parameter(description = "变量名") @PathVariable String variableName) {
        flowVariableService.removeVariable(instanceId, variableName);
        return Result.success();
    }

    /**
     * 查询流程实例的变量历史
     */
    @GetMapping("/{instanceId}/history")
    @Operation(summary = "查询流程实例的变量历史")
    @SaCheckPermission("flow:variable:list")
    public Result<List<Map<String, Object>>> getVariableHistory(
            @Parameter(description = "流程实例ID") @PathVariable Long instanceId) {
        List<Map<String, Object>> history = flowVariableService.getVariableHistory(instanceId);
        return Result.success(history);
    }

    /**
     * 根据变量搜索流程实例
     */
    @GetMapping("/search")
    @Operation(summary = "根据变量搜索流程实例")
    @SaCheckPermission("flow:variable:list")
    public Result<List<Long>> searchInstancesByVariable(
            @Parameter(description = "变量名") @RequestParam String variableName,
            @Parameter(description = "变量值") @RequestParam Object variableValue) {
        List<Long> instanceIds = flowVariableService.searchInstancesByVariable(variableName, variableValue);
        return Result.success(instanceIds);
    }
}
