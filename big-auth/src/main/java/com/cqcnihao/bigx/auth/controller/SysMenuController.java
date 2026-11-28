package com.cqcnihao.bigx.auth.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cqcnihao.bigx.auth.dto.MenuDTO;
import com.cqcnihao.bigx.auth.dto.MenuVO;
import com.cqcnihao.bigx.auth.service.MenuService;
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
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 菜单管理端点（/auth/menu/**），对齐前端 api/menu.js。
 */
@Tag(name = "菜单管理", description = "菜单树、菜单 CRUD、角色分配菜单")
@RestController
@RequestMapping("/auth/menu")
@RequiredArgsConstructor
@SaCheckLogin
@SmEncrypt
public class SysMenuController extends BaseController {

    private final MenuService menuService;

    @Operation(summary = "菜单树")
    @GetMapping("/tree")
    @SaCheckPermission("auth:menu:list")
    public Result<List<MenuVO>> tree() {
        return Result.success(menuService.tree());
    }

    @Operation(summary = "菜单扁平列表")
    @GetMapping("/list")
    @SaCheckPermission("auth:menu:list")
    public Result<List<MenuVO>> list() {
        return Result.success(menuService.list());
    }

    @Operation(summary = "新增菜单", description = "menuCode 由后端自动生成")
    @PostMapping
    @SaCheckPermission("auth:menu:create")
    @OperationLog(module = "菜单管理", operationType = "create", description = "新增菜单")
    public Result<MenuVO> create(@Valid @RequestBody MenuDTO dto) {
        return Result.success(menuService.create(dto));
    }

    @Operation(summary = "编辑菜单", description = "parentId 不可指向自身或后代")
    @PutMapping
    @SaCheckPermission("auth:menu:update")
    @OperationLog(module = "菜单管理", operationType = "update", description = "编辑菜单")
    public Result<MenuVO> update(@Valid @RequestBody MenuDTO dto) {
        return Result.success(menuService.update(dto));
    }

    @Operation(summary = "删除菜单", description = "级联删除整棵子树并清理角色绑定")
    @DeleteMapping("/{id}")
    @SaCheckPermission("auth:menu:delete")
    @OperationLog(module = "菜单管理", operationType = "delete", description = "删除菜单")
    public Result<Void> delete(@PathVariable Long id) {
        menuService.delete(id);
        return Result.success();
    }

    @Operation(summary = "查询角色已分配菜单", description = "roleId 为 sys_role.id，返回 sys_menu.id 数组")
    @GetMapping("/assigned/{roleId}")
    @SaCheckPermission("auth:menu:assign")
    public Result<List<Long>> assignedMenus(@PathVariable Long roleId) {
        return Result.success(menuService.getAssignedMenuIds(roleId));
    }

    @Operation(summary = "角色分配菜单", description = "全量覆盖；body 为 sys_menu.id 数组")
    @PostMapping("/assign/{roleId}")
    @SaCheckPermission("auth:menu:assign")
    @OperationLog(module = "菜单管理", operationType = "update", description = "角色分配菜单")
    public Result<Void> assignMenus(@PathVariable Long roleId, @RequestBody List<Long> menuIds) {
        menuService.assignMenus(roleId, menuIds);
        return Result.success();
    }
}