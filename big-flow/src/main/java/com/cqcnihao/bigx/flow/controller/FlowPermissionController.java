package com.cqcnihao.bigx.flow.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import com.cqcnihao.bigx.common.Result;
import com.cqcnihao.bigx.encrypt.annotation.SmEncrypt;
import com.cqcnihao.bigx.web.common.controller.BaseController;
import com.cqcnihao.bigx.web.common.service.SaTokenPermissionLoader;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

import java.util.*;

/**
 * 权限管理控制器
 * 提供权限配置查询和管理功能（基于 Sa-Token + flow_permission 表）
 * 
 * @author bigweb
 */
@Slf4j
@RestController
@RequestMapping("/flow/permission")
@Tag(name = "权限管理", description = "权限配置查询和管理")
@SmEncrypt
@RequiredArgsConstructor
@SaCheckLogin
public class FlowPermissionController extends BaseController {
    private final SaTokenPermissionLoader permissionLoader;

    private final JdbcTemplate jdbcTemplate;

    /**
     * 获取当前用户的权限列表
     */
    @GetMapping("/my-permissions")
    @Operation(summary = "获取我的权限", description = "查询当前登录用户的所有权限")
    public Result<List<String>> getMyPermissions() {
        Long loginId = Long.parseLong(String.valueOf(StpUtil.getLoginId()));
        List<String> permissions = permissionLoader.loadPermissions(loginId);

        log.info("查询用户权限: userId={}, count={}", loginId, permissions.size());
        return Result.success(permissions);
    }

    /**
     * 获取所有可用的权限点（从 flow_permission 表读取）
     */
    @GetMapping("/available")
    @Operation(summary = "获取可用权限点", description = "获取系统中所有可用的权限点列表")
    @SaCheckPermission("flow:permission:manage")
    public Result<Map<String, List<String>>> getAvailablePermissions() {
        Map<String, List<String>> permissionMap = new LinkedHashMap<>();

        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT module, perm_code FROM flow_permission ORDER BY module, id");

        for (Map<String, Object> row : rows) {
            String module = row.get("module") != null ? row.get("module").toString() : "other";
            String permCode = row.get("perm_code").toString();
            permissionMap.computeIfAbsent(module, k -> new ArrayList<>()).add(permCode);
        }

        log.info("查询可用权限点: modules={}", permissionMap.size());
        return Result.success(permissionMap);
    }

    /**
     * 检查用户是否有指定权限
     */
    @GetMapping("/check")
    @Operation(summary = "检查权限", description = "检查当前用户是否有指定权限")
    public Result<Boolean> checkPermission(
            @Parameter(description = "权限标识") @RequestParam String permission) {
        boolean hasPermission = StpUtil.hasPermission(permission);

        log.info("检查权限: userId={}, permission={}, has={}", StpUtil.getLoginId(), permission, hasPermission);
        return Result.success(hasPermission);
    }

    /**
     * 获取用户的角色列表
     */
    @GetMapping("/my-roles")
    @Operation(summary = "获取我的角色", description = "查询当前用户的角色列表")
    public Result<List<String>> getMyRoles() {
        Long loginId = Long.parseLong(String.valueOf(StpUtil.getLoginId()));
        List<String> roles = permissionLoader.loadRoles(loginId);

        log.info("查询用户角色: userId={}, roles={}", loginId, roles);
        return Result.success(roles);
    }
}