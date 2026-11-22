package com.cqcnihao.bigx.flow.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cqcnihao.bigx.common.Result;
import com.cqcnihao.bigx.encrypt.annotation.SmEncrypt;
import com.cqcnihao.bigx.web.common.controller.BaseController;
import com.cqcnihao.bigx.web.common.annotation.OperationLog;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 用户角色管理控制器
 * <p>
 * 管理 flow_user_role 表，实现给用户分配/取消流程角色。
 *
 * @author bigweb
 */
@Slf4j
@RestController
@RequestMapping("/flow/user-role")
@Tag(name = "用户角色管理", description = "用户与流程角色的分配/取消/查询")
@SmEncrypt
@RequiredArgsConstructor
@SaCheckLogin
public class FlowUserRoleController extends BaseController {
    private final JdbcTemplate jdbcTemplate;

    @PostMapping("/assign")
    @Operation(summary = "分配角色", description = "给指定用户分配一个流程角色")
    @SaCheckPermission("flow:role:assign")
    @OperationLog(module = "用户角色", operationType= "assign", description = "分配用户角色")
    public Result<Void> assignRole(
            @Parameter(description = "用户ID") @RequestParam String userId,
            @Parameter(description = "角色编码") @RequestParam String roleCode) {
        log.info("分配角色: userId={}, roleCode={}", userId, roleCode);
        jdbcTemplate.update(
                "INSERT IGNORE INTO flow_user_role (user_id, role_code) VALUES (?, ?)",
                userId, roleCode);
        return Result.success();
    }

    @PostMapping("/batch-assign")
    @Operation(summary = "批量分配角色", description = "给多个用户批量分配同一角色")
    @SaCheckPermission("flow:role:assign")
    @OperationLog(module = "用户角色", operationType= "batchAssign", description = "批量分配用户角色")
    public Result<Map<String, Object>> batchAssignRole(
            @RequestBody List<String> userIds,
            @Parameter(description = "角色编码") @RequestParam String roleCode) {
        log.info("批量分配角色: userIds={}, roleCode={}", userIds, roleCode);
        int count = 0;
        for (String userId : userIds) {
            count += jdbcTemplate.update(
                    "INSERT IGNORE INTO flow_user_role (user_id, role_code) VALUES (?, ?)",
                    userId, roleCode);
        }
        return Result.success(Map.of("assigned", count, "total", userIds.size()));
    }

    @PostMapping("/revoke")
    @Operation(summary = "取消角色", description = "取消指定用户的某个流程角色")
    @SaCheckPermission("flow:role:assign")
    @OperationLog(module = "用户角色", operationType= "revoke", description = "取消用户角色")
    public Result<Void> revokeRole(
            @Parameter(description = "用户ID") @RequestParam String userId,
            @Parameter(description = "角色编码") @RequestParam String roleCode) {
        log.info("取消角色: userId={}, roleCode={}", userId, roleCode);
        jdbcTemplate.update(
                "DELETE FROM flow_user_role WHERE user_id = ? AND role_code = ?",
                userId, roleCode);
        return Result.success();
    }

    @GetMapping("/roles/{userId}")
    @Operation(summary = "查询用户角色", description = "查询指定用户已分配的所有角色")
    @SaCheckPermission("flow:role:list")
    public Result<List<Map<String, Object>>> getUserRoles(
            @Parameter(description = "用户ID") @PathVariable String userId) {
        log.info("查询用户角色: userId={}", userId);
        List<Map<String, Object>> roles = jdbcTemplate.queryForList(
                "SELECT ur.role_code, r.role_name, r.description " +
                        "FROM flow_user_role ur " +
                        "INNER JOIN flow_role r ON ur.role_code = r.role_code " +
                        "WHERE ur.user_id = ?",
                userId);
        return Result.success(roles);
    }

    @GetMapping("/users")
    @Operation(summary = "查询角色下的用户", description = "查询指定角色下的所有用户")
    @SaCheckPermission("flow:role:list")
    public Result<List<String>> getRoleUsers(
            @Parameter(description = "角色编码") @RequestParam String roleCode) {
        log.info("查询角色用户: roleCode={}", roleCode);
        List<String> users = jdbcTemplate.queryForList(
                "SELECT user_id FROM flow_user_role WHERE role_code = ?",
                String.class, roleCode);
        return Result.success(users);
    }

    @GetMapping("/available-roles")
    @Operation(summary = "查询可用角色", description = "查询所有可用的流程角色列表")
    @SaCheckPermission("flow:role:list")
    public Result<List<Map<String, Object>>> listAvailableRoles() {
        log.info("查询可用角色");
        List<Map<String, Object>> roles = jdbcTemplate.queryForList(
                "SELECT role_code, role_name, description, status FROM flow_role WHERE status = 1 ORDER BY id");
        return Result.success(roles);
    }
}
