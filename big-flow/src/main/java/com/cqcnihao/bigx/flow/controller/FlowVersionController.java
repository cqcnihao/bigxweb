package com.cqcnihao.bigx.flow.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import com.cqcnihao.bigx.common.Result;
import com.cqcnihao.bigx.encrypt.annotation.SmEncrypt;
import com.cqcnihao.bigx.web.common.controller.BaseController;
import com.cqcnihao.bigx.web.common.annotation.OperationLog;
import com.cqcnihao.bigx.flow.entity.FlowVersion;
import com.cqcnihao.bigx.flow.service.FlowVersionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

/**
 * 流程版本管理控制器
 * 
 * @author bigweb
 */
@Slf4j
@RestController
@RequestMapping("/flow/version")
@Tag(name = "流程版本管理", description = "流程版本的发布、回滚、比较等操作")
@SmEncrypt
@RequiredArgsConstructor
@SaCheckLogin
public class FlowVersionController extends BaseController {
    private final FlowVersionService flowVersionService;

    /**
     * 校验参数用户ID与登录身份一致，防止越权操作
     */
    private void assertUserIdMatch(Long userId) {
        if (userId == null) return;
        String loginId = String.valueOf(StpUtil.getLoginIdDefaultNull());
        if (!String.valueOf(userId).equals(loginId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "不允许以其他用户身份操作");
        }
    }

    /**
     * 从登录上下文获取用户ID，若参数为空则自动填充
     */
    private Long resolveOperatorId(Long paramId) {
        if (paramId != null) {
            assertUserIdMatch(paramId);
            return paramId;
        }
        Object loginId = StpUtil.getLoginIdDefaultNull();
        if (loginId != null) {
            try {
                return Long.valueOf(String.valueOf(loginId));
            } catch (NumberFormatException e) {
                return null;
            }
        }
        return null;
    }

    @GetMapping("/list/{flowDefinitionId}")
    @Operation(summary = "查询版本列表", description = "查询指定流程定义的所有版本")
    @SaCheckPermission("flow:definition:list")
    public Result<List<FlowVersion>> listVersions(
            @Parameter(description = "流程定义ID") @PathVariable Long flowDefinitionId) {
        return Result.success(flowVersionService.listVersions(flowDefinitionId));
    }

    @GetMapping("/active/{flowDefinitionId}")
    @Operation(summary = "查询当前激活版本", description = "查询指定流程定义的当前激活版本")
    @SaCheckPermission("flow:definition:list")
    public Result<FlowVersion> getActiveVersion(
            @Parameter(description = "流程定义ID") @PathVariable Long flowDefinitionId) {
        return Result.success(flowVersionService.getActiveVersion(flowDefinitionId));
    }

    @GetMapping("/{versionId}")
    @Operation(summary = "查询版本详情", description = "根据ID查询版本详情")
    @SaCheckPermission("flow:definition:list")
    public Result<FlowVersion> getById(@PathVariable Long versionId) {
        return Result.success(flowVersionService.getById(versionId));
    }

    @PostMapping("/publish/{flowDefinitionId}")
    @Operation(summary = "发布新版本", description = "为指定流程定义发布新版本")
    @SaCheckPermission("flow:version:publish")
    @OperationLog(module = "流程版本", operationType= "publish", description = "发布新版本")
    public Result<FlowVersion> publishVersion(
            @Parameter(description = "流程定义ID") @PathVariable Long flowDefinitionId,
            @Parameter(description = "版本描述") @RequestParam(required = false) String description,
            @Parameter(description = "发布人ID") @RequestParam(required = false) Long publishBy,
            @Parameter(description = "发布人姓名") @RequestParam(required = false) String publishByName) {
        log.info("发布新版本: flowDefinitionId={}", flowDefinitionId);
        Long resolvedPublishBy = resolveOperatorId(publishBy);
        return Result.success(flowVersionService.publishVersion(flowDefinitionId, description, resolvedPublishBy, publishByName));
    }

    @PostMapping("/{versionId}/rollback")
    @Operation(summary = "回滚版本", description = "回滚到指定版本")
    @SaCheckPermission("flow:version:rollback")
    @OperationLog(module = "流程版本", operationType= "rollback", description = "回滚版本")
    public Result<Void> rollback(
            @Parameter(description = "版本ID") @PathVariable Long versionId,
            @Parameter(description = "操作人ID") @RequestParam(required = false) Long operateBy,
            @Parameter(description = "操作人姓名") @RequestParam(required = false) String operateByName) {
        log.info("回滚版本: versionId={}", versionId);
        Long resolvedOperateBy = resolveOperatorId(operateBy);
        flowVersionService.rollbackToVersion(versionId, resolvedOperateBy, operateByName);
        return Result.success();
    }

    @GetMapping("/compare")
    @Operation(summary = "版本比较", description = "比较两个版本的差异")
    @SaCheckPermission("flow:definition:list")
    public Result<String> compareVersions(
            @Parameter(description = "版本1 ID") @RequestParam Long versionId1,
            @Parameter(description = "版本2 ID") @RequestParam Long versionId2) {
        return Result.success(flowVersionService.compareVersions(versionId1, versionId2));
    }
}
