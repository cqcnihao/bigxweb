package com.cqcnihao.bigx.auth.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.cqcnihao.bigx.auth.dto.ConsistencyReportVO;
import com.cqcnihao.bigx.auth.dto.PermDTO;
import com.cqcnihao.bigx.auth.dto.PermVO;
import com.cqcnihao.bigx.auth.service.PermService;
import com.cqcnihao.bigx.common.Result;
import com.cqcnihao.bigx.encrypt.annotation.SmEncrypt;
import com.cqcnihao.bigx.web.common.annotation.OperationLog;
import com.cqcnihao.bigx.web.common.controller.BaseController;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 权限管理端点（/auth/perm/**），对齐前端 api/perm.js。
 */
@Tag(name = "权限管理", description = "权限树、权限 CRUD")
@RestController
@RequestMapping("/auth/perm")
@RequiredArgsConstructor
@SaCheckLogin
@SmEncrypt
public class SysPermController extends BaseController {

    private final PermService permService;

    @Operation(summary = "权限树", description = "管理页与角色分配权限弹窗共用")
    @GetMapping("/tree")
    @SaCheckPermission("auth:perm:list")
    public Result<List<PermVO>> tree() {
        return Result.success(permService.tree());
    }

    @Operation(summary = "分页查询权限", description = "扁平列表")
    @GetMapping("/page")
    @SaCheckPermission("auth:perm:list")
    @OperationLog(module = "权限管理", operationType = "query", description = "分页查询权限")
    public Result<IPage<PermVO>> page(
            @RequestParam(value = "current", defaultValue = "1") long current,
            @RequestParam(value = "size", defaultValue = "10") long size) {
        return Result.success(permService.page(current, size));
    }

    @Operation(summary = "新增权限")
    @PostMapping
    @SaCheckPermission("auth:perm:create")
    @OperationLog(module = "权限管理", operationType = "create", description = "新增权限")
    public Result<PermVO> create(@Valid @RequestBody PermDTO dto) {
        return Result.success(permService.create(dto));
    }

    @Operation(summary = "编辑权限", description = "parentId 不可指向自身或后代")
    @PutMapping
    @SaCheckPermission("auth:perm:update")
    @OperationLog(module = "权限管理", operationType = "update", description = "编辑权限")
    public Result<PermVO> update(@Valid @RequestBody PermDTO dto) {
        return Result.success(permService.update(dto));
    }

    @Operation(summary = "删除权限", description = "级联删除整棵子树并清理角色绑定")
    @DeleteMapping("/{id}")
    @SaCheckPermission("auth:perm:delete")
    @OperationLog(module = "权限管理", operationType = "delete", description = "删除权限")
    public Result<Void> delete(@PathVariable Long id) {
        permService.delete(id);
        return Result.success();
    }

    @Operation(summary = "权限一致性巡检", description = "悬空perms/孤儿权限码/重复绑定/角色双轨不匹配")
    @GetMapping("/consistency")
    @SaCheckPermission("auth:perm:consistency")
    @OperationLog(module = "权限管理", operationType = "query", description = "权限一致性巡检")
    public Result<ConsistencyReportVO> consistency() {
        return Result.success(permService.consistency());
    }
}