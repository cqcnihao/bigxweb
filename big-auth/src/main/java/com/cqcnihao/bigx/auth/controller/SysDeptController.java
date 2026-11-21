package com.cqcnihao.bigx.auth.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cqcnihao.bigx.auth.dto.DeptDTO;
import com.cqcnihao.bigx.auth.dto.DeptVO;
import com.cqcnihao.bigx.auth.service.DeptService;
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

@Tag(name = "部门管理", description = "部门树形 CRUD，内置根部门 ROOT 不可删除")
@RestController
@RequestMapping("/auth/dept")
@RequiredArgsConstructor
@SaCheckLogin
@SmEncrypt
public class SysDeptController extends BaseController {

    private final DeptService deptService;

    @Operation(summary = "部门树形列表", description = "用于部门管理页面展示")
    @GetMapping("/tree")
    @SaCheckPermission("auth:dept:list")
    @OperationLog(module = "部门管理", operationType = "query", description = "查询部门树")
    public Result<List<DeptVO>> tree() {
        return Result.success(deptService.tree());
    }

    @Operation(summary = "启用部门扁平列表", description = "用户分配部门弹窗数据源")
    @GetMapping("/list")
    @SaCheckPermission("auth:dept:list")
    public Result<List<DeptVO>> list() {
        return Result.success(deptService.listEnabled());
    }

    @Operation(summary = "根据 ID 查询部门")
    @GetMapping("/{id}")
    @SaCheckPermission("auth:dept:list")
    public Result<DeptVO> get(@PathVariable Long id) {
        return Result.success(deptService.getById(id));
    }

    @Operation(summary = "新增部门")
    @PostMapping
    @SaCheckPermission("auth:dept:create")
    @OperationLog(module = "部门管理", operationType = "create", description = "新增部门")
    public Result<DeptVO> create(@Valid @RequestBody DeptDTO dto) {
        return Result.success(deptService.create(dto));
    }

    @Operation(summary = "编辑部门")
    @PutMapping
    @SaCheckPermission("auth:dept:update")
    @OperationLog(module = "部门管理", operationType = "update", description = "编辑部门")
    public Result<DeptVO> update(@Valid @RequestBody DeptDTO dto) {
        return Result.success(deptService.update(dto));
    }

    @Operation(summary = "删除部门", description = "ROOT 内置根部门不可删除；有子部门或绑定用户时禁止删除")
    @DeleteMapping("/{id}")
    @SaCheckPermission("auth:dept:delete")
    @OperationLog(module = "部门管理", operationType = "delete", description = "删除部门")
    public Result<Void> delete(@PathVariable Long id) {
        deptService.delete(id);
        return Result.success();
    }
}