package com.cqcnihao.bigx.flow.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cqcnihao.bigx.common.Result;
import com.cqcnihao.bigx.encrypt.annotation.SmEncrypt;
import com.cqcnihao.bigx.web.common.controller.BaseController;
import com.cqcnihao.bigx.web.common.annotation.OperationLog;
import com.cqcnihao.bigx.flow.service.FlowMigrationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 流程迁移工具控制器
 * 
 * @author bigweb
 */
@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/flow/migration")
@Tag(name = "流程迁移工具", description = "流程定义的导入/导出、实例迁移、批量操作")
@SmEncrypt
@SaCheckPermission("flow:migration:manage")
public class FlowMigrationController extends BaseController {
    private final FlowMigrationService flowMigrationService;

    @PostMapping("/export")
    @Operation(summary = "导出流程定义", description = "导出指定的流程定义（包含BPMN文件和配置）")
    public Result<Map<String, Object>> exportDefinitions(
            @RequestBody List<Long> flowDefinitionIds) {
        log.info("导出流程定义: ids={}", flowDefinitionIds);
        return Result.success(flowMigrationService.exportDefinitions(flowDefinitionIds));
    }

    @PostMapping("/import")
    @Operation(summary = "导入流程定义", description = "从JSON数据导入流程定义")
    @OperationLog(module = "流程迁移", operationType= "import", description = "导入流程定义")
    public Result<Map<String, Object>> importDefinitions(
            @RequestBody String importData) {
        log.info("导入流程定义");
        return Result.success(flowMigrationService.importDefinitions(importData));
    }

    @PostMapping("/migrate")
    @Operation(summary = "迁移流程实例", description = "将流程实例从源定义迁移到目标定义")
    @OperationLog(module = "流程迁移", operationType= "migrate", description = "迁移流程实例")
    public Result<Map<String, Object>> migrateInstances(
            @Parameter(description = "源流程定义ID") @RequestParam Long sourceDefinitionId,
            @Parameter(description = "目标流程定义ID") @RequestParam Long targetDefinitionId,
            @Parameter(description = "是否迁移进行中的实例") @RequestParam(defaultValue = "true") boolean migrateRunning) {
        log.info("迁移流程实例: source={}, target={}", sourceDefinitionId, targetDefinitionId);
        return Result.success(flowMigrationService.migrateInstances(
                sourceDefinitionId, targetDefinitionId, migrateRunning));
    }

    @GetMapping("/compatibility")
    @Operation(summary = "检查兼容性", description = "检查两个流程定义之间的兼容性")
    public Result<Map<String, Object>> checkCompatibility(
            @Parameter(description = "源流程定义ID") @RequestParam Long sourceDefinitionId,
            @Parameter(description = "目标流程定义ID") @RequestParam Long targetDefinitionId) {
        return Result.success(flowMigrationService.checkCompatibility(sourceDefinitionId, targetDefinitionId));
    }

    @PostMapping("/batch-category")
    @Operation(summary = "批量更新分类", description = "批量更新流程定义的分类")
    @OperationLog(module = "流程迁移", operationType= "batchCategory", description = "批量更新分类")
    public Result<Integer> batchUpdateCategory(
            @RequestBody List<Long> flowDefinitionIds,
            @Parameter(description = "新分类") @RequestParam String newCategory) {
        log.info("批量更新分类: count={}, category={}", flowDefinitionIds.size(), newCategory);
        return Result.success(flowMigrationService.batchUpdateCategory(flowDefinitionIds, newCategory));
    }

    @PostMapping("/archive")
    @Operation(summary = "归档已完成实例", description = "归档指定天数之前的已完成流程实例")
    @OperationLog(module = "流程迁移", operationType= "archive", description = "归档已完成实例")
    public Result<Integer> archiveCompletedInstances(
            @Parameter(description = "清理多少天之前") @RequestParam(defaultValue = "90") int beforeDays) {
        log.info("归档已完成实例: beforeDays={}", beforeDays);
        return Result.success(flowMigrationService.archiveCompletedInstances(beforeDays));
    }

    @GetMapping("/archived")
    @Operation(summary = "查询已归档实例", description = "分页查询已归档的流程实例")
    @SaCheckPermission("flow:migration:list")
    public Result<Map<String, Object>> listArchivedInstances(
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") int pageNum,
            @Parameter(description = "每页数量") @RequestParam(defaultValue = "10") int pageSize,
            @Parameter(description = "关键词") @RequestParam(required = false) String keyword) {
        log.info("查询已归档实例: pageNum={}, pageSize={}", pageNum, pageSize);
        return Result.success(flowMigrationService.listArchivedInstances(pageNum, pageSize, keyword));
    }

    @PostMapping("/restore/{instanceId}")
    @Operation(summary = "恢复归档实例", description = "将已归档的流程实例恢复到正常状态")
    @SaCheckPermission("flow:migration:restore")
    @OperationLog(module = "流程迁移", operationType= "restore", description = "恢复归档实例")
    public Result<Void> restoreArchivedInstance(
            @Parameter(description = "实例ID") @PathVariable Long instanceId) {
        log.info("恢复归档实例: instanceId={}", instanceId);
        flowMigrationService.restoreArchivedInstance(instanceId);
        return Result.success();
    }

    @GetMapping("/archive-stats")
    @Operation(summary = "归档统计", description = "获取归档实例的统计数据")
    @SaCheckPermission("flow:migration:stats")
    public Result<Map<String, Object>> getArchiveStats() {
        log.info("查询归档统计");
        return Result.success(flowMigrationService.getArchiveStats());
    }
}
