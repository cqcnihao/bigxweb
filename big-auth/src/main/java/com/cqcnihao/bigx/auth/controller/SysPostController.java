package com.cqcnihao.bigx.auth.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cqcnihao.bigx.auth.dto.PostDTO;
import com.cqcnihao.bigx.auth.dto.PostVO;
import com.cqcnihao.bigx.auth.service.PostService;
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
 * 岗位管理端点（/auth/post/**）。行政岗位维度，与角色（权限集合）、部门（组织树）正交；
 * 用户-岗位关联在用户管理编辑弹窗内全量覆盖式维护（对齐角色分配惯例）。
 */
@Tag(name = "岗位管理", description = "岗位 CRUD 与关联用户数统计")
@RestController
@RequestMapping("/auth/post")
@RequiredArgsConstructor
@SaCheckLogin
@SmEncrypt
public class SysPostController extends BaseController {

    private final PostService postService;

    @Operation(summary = "岗位全量列表", description = "管理页展示 + 用户分配岗位弹窗数据源")
    @GetMapping("/list")
    @SaCheckPermission("auth:post:list")
    @OperationLog(module = "岗位管理", operationType = "query", description = "查询岗位列表")
    public Result<List<PostVO>> list() {
        return Result.success(postService.list());
    }

    @Operation(summary = "新增岗位", description = "postCode 唯一，小写字母开头")
    @PostMapping
    @SaCheckPermission("auth:post:create")
    @OperationLog(module = "岗位管理", operationType = "create", description = "新增岗位")
    public Result<PostVO> create(@Valid @RequestBody PostDTO dto) {
        return Result.success(postService.create(dto));
    }

    @Operation(summary = "编辑岗位", description = "postCode 创建后不可修改")
    @PutMapping
    @SaCheckPermission("auth:post:update")
    @OperationLog(module = "岗位管理", operationType = "update", description = "编辑岗位")
    public Result<PostVO> update(@Valid @RequestBody PostDTO dto) {
        return Result.success(postService.update(dto));
    }

    @Operation(summary = "删除岗位", description = "有关联用户时禁止删除")
    @DeleteMapping("/{postId}")
    @SaCheckPermission("auth:post:delete")
    @OperationLog(module = "岗位管理", operationType = "delete", description = "删除岗位")
    public Result<Void> delete(@PathVariable Long postId) {
        postService.delete(postId);
        return Result.success();
    }
}
