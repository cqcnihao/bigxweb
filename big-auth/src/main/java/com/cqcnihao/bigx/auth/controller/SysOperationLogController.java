package com.cqcnihao.bigx.auth.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.cqcnihao.bigx.common.Result;
import com.cqcnihao.bigx.common.dto.PageDTO;
import com.cqcnihao.bigx.encrypt.annotation.SmEncrypt;
import com.cqcnihao.bigx.web.common.controller.BaseController;
import com.cqcnihao.bigx.web.common.entity.OperationLogEntity;
import com.cqcnihao.bigx.auth.service.OperationLogQueryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 操作日志审计端点（/auth/oplog/**）。
 * 写侧埋点在 web-common OperationLogAspect（标注 @OperationLog 的接口异步落库），
 * 本控制器只读查询——审计数据保轨迹，不提供删除端点（与登录日志同一原则）。
 */
@Tag(name = "操作日志", description = "操作审计日志分页查询")
@RestController
@RequestMapping("/auth/oplog")
@RequiredArgsConstructor
@SaCheckLogin
@SmEncrypt
public class SysOperationLogController extends BaseController {

    private final OperationLogQueryService operationLogQueryService;

    @Operation(summary = "分页查询操作日志",
            description = "keyword 模糊匹配 URI/描述；module/operationType/responseStatus 精确；时间范围 yyyy-MM-dd HH:mm:ss")
    @GetMapping("/page")
    @SaCheckPermission("auth:oplog:list")
    public Result<IPage<OperationLogEntity>> page(
            PageDTO page,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String module,
            @RequestParam(required = false) String operationType,
            @RequestParam(required = false) String responseStatus,
            @RequestParam(required = false) String beginTime,
            @RequestParam(required = false) String endTime) {
        return Result.success(operationLogQueryService.page(
                page, keyword, module, operationType, responseStatus, beginTime, endTime));
    }
}
