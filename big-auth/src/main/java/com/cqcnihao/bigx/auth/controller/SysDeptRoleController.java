package com.cqcnihao.bigx.auth.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cqcnihao.bigx.auth.entity.SysDeptRole;
import com.cqcnihao.bigx.auth.entity.SysRole;
import com.cqcnihao.bigx.auth.mapper.SysDeptRoleMapper;
import com.cqcnihao.bigx.auth.mapper.SysRoleMapper;
import com.cqcnihao.bigx.common.Result;
import com.cqcnihao.bigx.encrypt.annotation.SmEncrypt;
import com.cqcnihao.bigx.web.common.annotation.OperationLog;
import com.cqcnihao.bigx.web.common.controller.BaseController;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Tag(name = "部门角色分配", description = "给部门批量分配角色，该部门下所有用户自动继承这些角色的功能权限和数据权限")
@RestController
@RequestMapping("/auth/dept-role")
@RequiredArgsConstructor
@SaCheckLogin
@SmEncrypt
public class SysDeptRoleController extends BaseController {

    private final SysDeptRoleMapper deptRoleMapper;
    private final SysRoleMapper roleMapper;

    @Operation(summary = "查询部门已分配的角色", description = "返回当前已绑定的角色编码列表 + 系统所有启用角色的完整列表")
    @GetMapping("/{deptId}")
    @SaCheckPermission("auth:dept:list")
    public Result<Map<String, Object>> listByDept(@PathVariable Long deptId) {
        List<SysDeptRole> assigned = deptRoleMapper.selectList(
                new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<SysDeptRole>()
                        .eq("dept_id", deptId));
        List<String> assignedCodes = assigned.stream()
                .map(SysDeptRole::getRoleCode)
                .collect(Collectors.toList());

        List<SysRole> allRoles = roleMapper.selectList(
                new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<SysRole>()
                        .eq("status", 1)
                        .orderByAsc("sort"));

        Map<String, Object> result = new HashMap<>();
        result.put("assignedRoleCodes", assignedCodes);
        result.put("allRoles", allRoles);
        return Result.success(result);
    }

    @Operation(summary = "全量覆盖分配角色", description = "传入 roleCode 数组，先删后插；数组为空则清空该部门所有角色绑定")
    @PostMapping("/{deptId}")
    @SaCheckPermission("auth:dept:update")
    @OperationLog(module = "部门管理", operationType = "update", description = "部门分配角色")
    @Transactional(rollbackFor = Exception.class) // 修复：先删后插无事务，中途异常曾导致部门角色全部丢失
    public Result<Void> assign(@PathVariable Long deptId, @RequestBody List<String> roleCodes) {
        deptRoleMapper.delete(
                new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<SysDeptRole>()
                        .eq("dept_id", deptId));
        if (roleCodes != null && !roleCodes.isEmpty()) {
            for (String code : roleCodes) {
                SysDeptRole dr = new SysDeptRole();
                dr.setDeptId(deptId);
                dr.setRoleCode(code);
                deptRoleMapper.insert(dr);
            }
        }
        return Result.success();
    }

    @Operation(summary = "新增单条部门角色绑定", description = "幂等；已存在则忽略")
    @PostMapping("/{deptId}/{roleCode}")
    @SaCheckPermission("auth:dept:update")
    @OperationLog(module = "部门管理", operationType = "create", description = "部门新增角色绑定")
    public Result<Void> add(@PathVariable Long deptId, @PathVariable String roleCode) {
        Long count = deptRoleMapper.selectCount(
                new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<SysDeptRole>()
                        .eq("dept_id", deptId)
                        .eq("role_code", roleCode));
        if (count == null || count == 0) {
            SysDeptRole dr = new SysDeptRole();
            dr.setDeptId(deptId);
            dr.setRoleCode(roleCode);
            deptRoleMapper.insert(dr);
        }
        return Result.success();
    }

    @Operation(summary = "删除单条部门角色绑定", description = "解除该部门与指定角色的绑定")
    @DeleteMapping("/{deptId}/{roleCode}")
    @SaCheckPermission("auth:dept:update")
    @OperationLog(module = "部门管理", operationType = "delete", description = "部门删除角色绑定")
    public Result<Void> remove(@PathVariable Long deptId, @PathVariable String roleCode) {
        deptRoleMapper.delete(
                new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<SysDeptRole>()
                        .eq("dept_id", deptId)
                        .eq("role_code", roleCode));
        return Result.success();
    }
}