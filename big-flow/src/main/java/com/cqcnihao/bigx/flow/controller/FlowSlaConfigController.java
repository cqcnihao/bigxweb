package com.cqcnihao.bigx.flow.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.cqcnihao.bigx.common.Result;
import com.cqcnihao.bigx.encrypt.annotation.SmEncrypt;
import com.cqcnihao.bigx.web.common.controller.BaseController;
import com.cqcnihao.bigx.web.common.annotation.OperationLog;
import com.cqcnihao.bigx.flow.entity.FlowSlaConfig;
import com.cqcnihao.bigx.flow.service.FlowSlaConfigService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 流程 SLA 配置控制器
 *
 * @author bigweb
 */
@Slf4j
@RestController
@RequestMapping("/flow/sla")
@Tag(name = "流程SLA管理", description = "流程SLA配置与告警")
@SmEncrypt
@RequiredArgsConstructor
@SaCheckLogin
public class FlowSlaConfigController extends BaseController {
    private final FlowSlaConfigService flowSlaConfigService;

    @GetMapping("/page")
    @Operation(summary = "分页查询SLA配置", description = "分页查询SLA配置列表")
    @SaCheckPermission("flow:sla:list")
    public Result<IPage<FlowSlaConfig>> page(
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") int pageNum,
            @Parameter(description = "每页大小") @RequestParam(defaultValue = "10") int pageSize,
            @Parameter(description = "流程定义ID") @RequestParam(required = false) Long flowDefinitionId,
            @Parameter(description = "是否启用") @RequestParam(required = false) Integer enabled) {
        log.info("分页查询SLA配置: pageNum={}, pageSize={}, flowDefinitionId={}, enabled={}", pageNum, pageSize, flowDefinitionId, enabled);
        IPage<FlowSlaConfig> page = flowSlaConfigService.pageConfigs(pageNum, pageSize, flowDefinitionId, enabled);
        return Result.success(page);
    }

    @GetMapping("/list/{flowDefinitionId}")
    @Operation(summary = "查询流程SLA配置", description = "查询指定流程定义的全部SLA配置")
    @SaCheckPermission("flow:sla:list")
    public Result<List<FlowSlaConfig>> listByDefinition(
            @Parameter(description = "流程定义ID") @PathVariable Long flowDefinitionId) {
        log.info("查询流程SLA配置: flowDefinitionId={}", flowDefinitionId);
        List<FlowSlaConfig> list = flowSlaConfigService.listByDefinitionId(flowDefinitionId);
        return Result.success(list);
    }

    @GetMapping("/{id}")
    @Operation(summary = "查询SLA配置详情", description = "根据ID查询SLA配置详情")
    @SaCheckPermission("flow:sla:list")
    public Result<FlowSlaConfig> getById(
            @Parameter(description = "SLA配置ID") @PathVariable Long id) {
        log.info("查询SLA配置详情: id={}", id);
        FlowSlaConfig config = flowSlaConfigService.getById(id);
        return Result.success(config);
    }

    @PostMapping
    @Operation(summary = "创建SLA配置", description = "创建新的SLA配置")
    @SaCheckPermission("flow:sla:create")
    @OperationLog(module = "SLA配置", operationType= "create", description = "创建SLA配置")
    public Result<FlowSlaConfig> create(
            @Validated @RequestBody FlowSlaConfig config) {
        log.info("创建SLA配置: {}", config);
        FlowSlaConfig created = flowSlaConfigService.createConfig(config);
        return Result.success(created);
    }

    @PutMapping("/{id}")
    @Operation(summary = "更新SLA配置", description = "更新SLA配置")
    @SaCheckPermission("flow:sla:update")
    @OperationLog(module = "SLA配置", operationType= "update", description = "更新SLA配置")
    public Result<FlowSlaConfig> update(
            @Parameter(description = "SLA配置ID") @PathVariable Long id,
            @Validated @RequestBody FlowSlaConfig config) {
        log.info("更新SLA配置: id={}", id);
        config.setId(id);
        FlowSlaConfig updated = flowSlaConfigService.updateConfig(config);
        return Result.success(updated);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "删除SLA配置", description = "删除SLA配置")
    @SaCheckPermission("flow:sla:delete")
    @OperationLog(module = "SLA配置", operationType= "delete", description = "删除SLA配置")
    public Result<Void> delete(
            @Parameter(description = "SLA配置ID") @PathVariable Long id) {
        log.info("删除SLA配置: id={}", id);
        flowSlaConfigService.deleteConfig(id);
        return Result.success();
    }

    @PostMapping("/{id}/toggle")
    @Operation(summary = "切换SLA启用状态", description = "切换SLA配置的启用/禁用状态")
    @SaCheckPermission("flow:sla:update")
    @OperationLog(module = "SLA配置", operationType= "toggle", description = "切换SLA启用状态")
    public Result<Void> toggle(
            @Parameter(description = "SLA配置ID") @PathVariable Long id,
            @Parameter(description = "启用状态: 1-启用, 0-禁用") @RequestParam Integer enabled) {
        log.info("切换SLA启用状态: id={}, enabled={}", id, enabled);
        flowSlaConfigService.toggleEnabled(id, enabled);
        return Result.success();
    }

    @PostMapping("/check")
    @Operation(summary = "手动触发SLA检查", description = "手动执行SLA检查并触发告警")
    @SaCheckPermission("flow:sla:check")
    @OperationLog(module = "SLA配置", operationType= "check", description = "手动触发SLA检查")
    public Result<Map<String, Object>> checkAndAlert() {
        log.info("手动触发SLA检查");
        int alertCount = flowSlaConfigService.checkAndAlert();
        return Result.success(Map.of("alertCount", alertCount));
    }
}
