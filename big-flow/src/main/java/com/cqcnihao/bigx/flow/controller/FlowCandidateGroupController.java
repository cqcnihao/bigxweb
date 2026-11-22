package com.cqcnihao.bigx.flow.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.cqcnihao.bigx.common.Result;
import com.cqcnihao.bigx.encrypt.annotation.SmEncrypt;
import com.cqcnihao.bigx.web.common.controller.BaseController;
import com.cqcnihao.bigx.web.common.annotation.OperationLog;
import com.cqcnihao.bigx.flow.dto.AddGroupMembersRequest;
import com.cqcnihao.bigx.flow.dto.CreateCandidateGroupRequest;
import com.cqcnihao.bigx.flow.dto.UpdateCandidateGroupRequest;
import com.cqcnihao.bigx.flow.entity.FlowCandidateGroup;
import com.cqcnihao.bigx.flow.service.FlowCandidateGroupService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 流程候选组管理控制器
 * 
 * @author bigweb
 */
@Slf4j
@RestController
@RequestMapping("/flow/candidate-group")
@Tag(name = "流程候选组管理", description = "候选组的增删改查和成员管理")
@SmEncrypt
@RequiredArgsConstructor
@SaCheckLogin
public class FlowCandidateGroupController extends BaseController {
    private final FlowCandidateGroupService candidateGroupService;

    /**
     * 分页查询候选组列表
     */
    @GetMapping("/page")
    @Operation(summary = "分页查询候选组列表", description = "支持按组编码或组名称关键词搜索")
    @SaCheckPermission("flow:candidate-group:list")
    public Result<IPage<FlowCandidateGroup>> page(
            @Parameter(description = "页码", example = "1") @RequestParam(defaultValue = "1") int pageNum,
            @Parameter(description = "每页大小", example = "10") @RequestParam(defaultValue = "10") int pageSize,
            @Parameter(description = "关键词") @RequestParam(required = false) String keyword) {
        log.info("分页查询候选组: pageNum={}, pageSize={}, keyword={}", pageNum, pageSize, keyword);
        IPage<FlowCandidateGroup> page = candidateGroupService.pageGroups(pageNum, pageSize, keyword);
        return Result.success(page);
    }

    /**
     * 创建候选组
     */
    @PostMapping
    @Operation(summary = "创建候选组", description = "创建新的候选组，组编码必须唯一")
    @SaCheckPermission("flow:candidate-group:create")
    @OperationLog(module = "流程候选组", operationType= "create", description = "创建候选组")
    public Result<Long> create(
            @Validated @RequestBody CreateCandidateGroupRequest request,
            @Parameter(description = "当前用户ID", example = "1001") @RequestParam Long userId,
            @Parameter(description = "当前用户姓名", example = "张三") @RequestParam String userName) {
        log.info("创建候选组: groupCode={}, groupName={}", request.getGroupCode(), request.getGroupName());
        Long id = candidateGroupService.createGroup(request, userId, userName);
        return Result.success(id);
    }

    /**
     * 更新候选组
     */
    @PutMapping("/{id}")
    @Operation(summary = "更新候选组", description = "更新候选组的基本信息")
    @SaCheckPermission("flow:candidate-group:update")
    @OperationLog(module = "流程候选组", operationType= "update", description = "更新候选组")
    public Result<Void> update(
            @PathVariable Long id,
            @Validated @RequestBody UpdateCandidateGroupRequest request,
            @Parameter(description = "当前用户ID", example = "1001") @RequestParam Long userId,
            @Parameter(description = "当前用户姓名", example = "张三") @RequestParam String userName) {
        request.setId(id);
        log.info("更新候选组: groupId={}", id);
        candidateGroupService.updateGroup(request, userId, userName);
        return Result.success();
    }

    /**
     * 删除候选组
     */
    @DeleteMapping("/{id}")
    @Operation(summary = "删除候选组", description = "删除候选组及其所有成员")
    @SaCheckPermission("flow:candidate-group:delete")
    @OperationLog(module = "流程候选组", operationType= "delete", description = "删除候选组")
    public Result<Void> delete(@PathVariable Long id) {
        log.info("删除候选组: groupId={}", id);
        candidateGroupService.deleteGroup(id);
        return Result.success();
    }

    /**
     * 启用/禁用候选组
     */
    @PutMapping("/{id}/status")
    @Operation(summary = "启用/禁用候选组", description = "切换候选组的启用状态")
    @SaCheckPermission("flow:candidate-group:update")
    @OperationLog(module = "流程候选组", operationType= "toggle", description = "切换候选组状态")
    public Result<Void> toggleStatus(
            @PathVariable Long id,
            @Parameter(description = "状态：0-禁用，1-启用", example = "1") @RequestParam Integer status) {
        log.info("切换候选组状态: groupId={}, status={}", id, status);
        candidateGroupService.toggleStatus(id, status);
        return Result.success();
    }

    /**
     * 查询候选组的成员列表
     */
    @GetMapping("/{id}/members")
    @Operation(summary = "查询候选组的成员列表", description = "获取指定候选组的所有成员用户ID")
    @SaCheckPermission("flow:candidate-group:list")
    public Result<List<String>> getMembers(@PathVariable Long id) {
        log.info("查询候选组成员: groupId={}", id);
        List<String> members = candidateGroupService.getGroupMembers(id);
        return Result.success(members);
    }

    /**
     * 添加组成员
     */
    @PostMapping("/members")
    @Operation(summary = "添加组成员", description = "向指定候选组添加多个成员")
    @SaCheckPermission("flow:candidate-group:manage-members")
    @OperationLog(module = "流程候选组", operationType= "addMembers", description = "添加组成员")
    public Result<Void> addMembers(
            @Validated @RequestBody AddGroupMembersRequest request,
            @Parameter(description = "当前用户ID", example = "1001") @RequestParam Long userId) {
        log.info("添加组成员: groupId={}, count={}", request.getGroupId(), request.getUserIds().size());
        candidateGroupService.addMembers(request, userId);
        return Result.success();
    }

    /**
     * 移除组成员
     */
    @DeleteMapping("/{groupId}/members")
    @Operation(summary = "移除组成员", description = "从指定候选组移除多个成员")
    @SaCheckPermission("flow:candidate-group:manage-members")
    @OperationLog(module = "流程候选组", operationType= "removeMembers", description = "移除组成员")
    public Result<Void> removeMembers(
            @PathVariable Long groupId,
            @Parameter(description = "用户ID列表") @RequestParam List<String> userIds) {
        log.info("移除组成员: groupId={}, count={}", groupId, userIds.size());
        candidateGroupService.removeMembers(groupId, userIds);
        return Result.success();
    }
}
