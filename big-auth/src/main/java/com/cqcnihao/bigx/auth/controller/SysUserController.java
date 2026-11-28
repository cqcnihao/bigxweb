package com.cqcnihao.bigx.auth.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.cqcnihao.bigx.auth.dto.UserDTO;
import com.cqcnihao.bigx.auth.dto.UserVO;
import com.cqcnihao.bigx.auth.service.UserService;
import com.cqcnihao.bigx.common.Result;
import com.cqcnihao.bigx.encrypt.annotation.SmEncrypt;
import com.cqcnihao.bigx.web.common.annotation.OperationLog;
import com.cqcnihao.bigx.web.common.controller.BaseController;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 用户管理端点（/auth/user/**）。
 * <p>
 * 对齐前端 bigxvue api/user.js 契约；权限编码与 sys_permission 种子数据严格一致
 * （auth:user:list/create/update/delete/assignRole）。类级 @SmEncrypt：
 * 请求体走 SM4 信封解密，响应走国密加密（登录后接口，无明文豁免）。
 */
@Tag(name = "用户管理", description = "用户 CRUD、分配角色、重置密码")
@RestController
@RequestMapping("/auth/user")
@RequiredArgsConstructor
@SaCheckLogin
@SmEncrypt
public class SysUserController extends BaseController {

    private final UserService userService;

    @Operation(summary = "分页查询用户", description = "keyword 模糊匹配用户名/昵称")
    @GetMapping("/page")
    @SaCheckPermission("auth:user:list")
    @OperationLog(module = "用户管理", operationType = "query", description = "分页查询用户")
    public Result<IPage<UserVO>> page(
            @RequestParam(value = "current", defaultValue = "1") long current,
            @RequestParam(value = "size", defaultValue = "10") long size,
            @RequestParam(required = false) String keyword) {
        return Result.success(userService.page(current, size, keyword));
    }

    @Operation(summary = "根据 ID 查询用户")
    @GetMapping("/{id}")
    @SaCheckPermission("auth:user:list")
    public Result<UserVO> get(@PathVariable Long id) {
        return Result.success(userService.getById(id));
    }

    @Operation(summary = "新增用户")
    @PostMapping
    @SaCheckPermission("auth:user:create")
    @OperationLog(module = "用户管理", operationType = "create", description = "新增用户")
    public Result<UserVO> create(@Valid @RequestBody UserDTO dto) {
        return Result.success(userService.create(dto));
    }

    @Operation(summary = "编辑用户", description = "username 不可修改；password 为空则不修改密码")
    @PutMapping
    @SaCheckPermission("auth:user:update")
    @OperationLog(module = "用户管理", operationType = "update", description = "编辑用户")
    public Result<UserVO> update(@Valid @RequestBody UserDTO dto) {
        return Result.success(userService.update(dto));
    }

    @Operation(summary = "删除用户", description = "内置 admin 与当前登录账号不可删除")
    @DeleteMapping("/{id}")
    @SaCheckPermission("auth:user:delete")
    @OperationLog(module = "用户管理", operationType = "delete", description = "删除用户")
    public Result<Void> delete(@PathVariable Long id) {
        userService.delete(id);
        return Result.success();
    }

    @Operation(summary = "分配角色", description = "全量覆盖式；body 为 sys_role.id 数组，内置 admin 的 admin 角色不可摘除")
    @PostMapping("/{userId}/roles")
    @SaCheckPermission("auth:user:assignRole")
    @OperationLog(module = "用户管理", operationType = "update", description = "分配角色")
    public Result<Void> assignRoles(@PathVariable Long userId, @RequestBody List<Long> roleIds) {
        userService.assignRoles(userId, roleIds);
        return Result.success();
    }

    @Operation(summary = "重置密码", description = "重置为初始密码 admin123")
    @PostMapping("/{userId}/reset-password")
    @SaCheckPermission("auth:user:update")
    @OperationLog(module = "用户管理", operationType = "update", description = "重置用户密码")
    public Result<Void> resetPassword(@PathVariable Long userId) {
        userService.resetPassword(userId);
        return Result.success();
    }

    @Operation(summary = "踢人下线", description = "force logout target user session")
    @PostMapping("/{userId}/kickout")
    @SaCheckPermission("auth:kickout")
    @OperationLog(module = "用户管理", operationType = "update", description = "踢人下线")
    public Result<Void> kickout(@PathVariable Long userId) {
        userService.kickout(userId);
        return Result.success();
    }
}
