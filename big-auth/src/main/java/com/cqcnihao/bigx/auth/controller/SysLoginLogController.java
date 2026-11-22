package com.cqcnihao.bigx.auth.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.cqcnihao.bigx.auth.dto.LoginLogVO;
import com.cqcnihao.bigx.auth.service.LoginLogService;
import com.cqcnihao.bigx.common.Result;
import com.cqcnihao.bigx.encrypt.annotation.SmEncrypt;
import com.cqcnihao.bigx.web.common.controller.BaseController;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.context.MessageSource;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Locale;

import static ch.qos.logback.core.joran.spi.ConsoleTarget.SystemOut;

/**
 * 登录审计日志端点（/auth/loginlog/**）。写侧埋点在 AuthServiceImpl.login（成功/失败均落库），
 * 本控制器只提供管理端查询。审计数据只读，不提供删除端点（保留完整审计轨迹）。
 */
@Tag(name = "登录日志", description = "登录审计日志分页查询")
@RestController
@RequestMapping("/auth/loginlog")
@RequiredArgsConstructor
@SaCheckLogin
@SmEncrypt
public class SysLoginLogController extends BaseController {

    private final LoginLogService loginLogService;
    private final MessageSource messageSource;
    @Operation(summary = "分页查询登录日志", description = "username 模糊、loginStatus 精确可选过滤，按时间倒序")
    @GetMapping("/page")
    @SaCheckPermission("auth:loginlog:list")
    public Result<IPage<LoginLogVO>> page(
            @RequestParam(value = "pageNum", defaultValue = "1") long pageNum,
            @RequestParam(value = "pageSize", defaultValue = "10") long pageSize,
            @RequestParam(required = false) String username,
            @RequestParam(required = false) Integer loginStatus) {

            System.err.println(messageSource.getMessage("dict.loginStatus.success", null, Locale.getDefault()));

            System.err.println(messageSource.getMessage("dict.loginStatus.fail", null, Locale.getDefault()));

        return Result.success(loginLogService.page(pageNum, pageSize, username, loginStatus));
    }
}