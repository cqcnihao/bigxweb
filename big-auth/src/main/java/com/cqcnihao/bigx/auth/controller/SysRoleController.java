package com.cqcnihao.bigx.auth.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.cqcnihao.bigx.auth.dto.RoleDTO;
import com.cqcnihao.bigx.auth.dto.RoleVO;
import com.cqcnihao.bigx.auth.service.RoleService;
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
 * 角色管理端点（/auth/role/**），对齐前端 api/role.js。
 */
@Tag(name = "角色管理", description = "角色 CRUD、分配权限")
@RestController
@RequestMapping("/auth/role")
@RequiredArgsConstructor
@SaCheckLogin
@SmEncrypt
public class SysRoleController extends BaseController {

    private final RoleService roleService;

    @Operation(summary = "分页查询角色", description = "records 含 permIds 回显")
    @GetMapping("/page")
    @SaCheckPermission("auth:role:list")
    @OperationLog(module = "角色管理", operationType = "query", description = "分页查询角色")
    public Result<IPage<RoleVO>> page(
            @RequestParam(value = "current", defaultValue = "1") long current,
            @RequestParam(value = "size", defaultValue = "10") long size) {
        return Result.success(roleService.page(current, size));
    }

    @Operation(summary = "启用角色列表", description = "用户分配角色弹窗数据源")
    @GetMapping("/list")
    @SaCheckPermission("auth:role:list")
    public Result<List<RoleVO>> list() {
        return Result.success(roleService.listEnabled());
    }

    @Operation(summary = "根据 ID 查询角色")
    @GetMapping("/{id}")
    @SaCheckPermission("auth:role:list")
    public Result<RoleVO> get(@PathVariable Long id) {
        return Result.success(roleService.getById(id));
    }
    @Operation(summary = "新增角色")
    @PostMapping
    @SaCheckPermission("auth:role:create")
    @OperationLog(module = "角色管理", operationType = "create", description = "新增角色")
    public Result<RoleVO> create(@Valid @RequestBody RoleDTO dto) {
        return Result.success(roleService.create(dto));
    }

    @Operation(summary = "编辑角色", description = "内置 admin 角色编码不可修改")
    @PutMapping
    @SaCheckPermission("auth:role:update")
    @OperationLog(module = "角色管理", operationType = "update", description = "编辑角色")
    public Result<RoleVO> update(@Valid @RequestBody RoleDTO dto) {
        return Result.success(roleService.update(dto));
    }

    @Operation(summary = "删除角色", description = "内置 admin/manager/user 不可删除；级联清理绑定")
    @DeleteMapping("/{id}")
    @SaCheckPermission("auth:role:delete")
    @OperationLog(module = "角色管理", operationType = "delete", description = "删除角色")
    public Result<Void> delete(@PathVariable Long id) {
        roleService.delete(id);
        return Result.success();
    }

    @Operation(summary = "分配权限", description = "全量覆盖；body 为 sys_permission.id 数组；admin 角色绑定不可修改")
    @PostMapping("/{roleId}/perms")
    @SaCheckPermission("auth:role:assignPerm")
    @OperationLog(module = "角色管理", operationType = "update", description = "角色分配权限")
    public Result<Void> assignPerms(@PathVariable Long roleId, @RequestBody List<Long> permIds) {
        roleService.assignPerms(roleId, permIds);
        return Result.success();
    }
}