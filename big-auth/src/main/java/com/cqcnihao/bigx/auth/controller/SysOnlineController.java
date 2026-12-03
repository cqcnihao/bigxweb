package com.cqcnihao.bigx.auth.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cqcnihao.bigx.auth.dto.OnlineUserVO;
import com.cqcnihao.bigx.auth.entity.SysUser;
import com.cqcnihao.bigx.auth.mapper.SysUserMapper;
import com.cqcnihao.bigx.auth.service.UserService;
import com.cqcnihao.bigx.common.Result;
import com.cqcnihao.bigx.common.dto.PageDTO;
import com.cqcnihao.bigx.web.common.annotation.OperationLog;
import com.cqcnihao.bigx.web.common.controller.BaseController;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 在线用户管理端点（/auth/online/**）。
 * <p>
 * 基于 Sa-Token 会话存储（JacksonSaTokenDao SCAN）枚举在线会话，
 * 联查 sys_user 展示用户名/昵称；踢下线复用 UserService.kickout，
 * 与用户管理页共用权限码 auth:kickout。
 */
@Tag(name = "在线管理", description = "在线用户查询、强制下线")
@RestController
@RequestMapping("/auth/online")
@RequiredArgsConstructor
@SaCheckLogin
public class SysOnlineController extends BaseController {

    private final SysUserMapper userMapper;
    private final UserService userService;

    @Operation(summary = "查询在线用户", description = "枚举 Sa-Token 在线会话并联查用户信息，支持按用户名/昵称过滤")
    @GetMapping("/list")
    @SaCheckPermission("auth:online:list")
    @OperationLog(module = "在线管理", operationType = "query", description = "查询在线用户")
    public Result<IPage<OnlineUserVO>> list(
            PageDTO page,
            @RequestParam(required = false) String keyword) {

        // 1. 枚举所有在线 token（底层 Redis SCAN，非阻塞）
        //    注意：searchTokenValue 返回的是完整 Redis key（如 "satoken:login:token:xxx"），
        //    但 getLoginIdByToken / getLoginDeviceByToken / getTokenTimeout 期望的是纯 token 值，
        //    所以需要截掉前缀（splicingKeyTokenValue("") 就是这个前缀）
        String tokenKeyPrefix = StpUtil.getStpLogic().splicingKeyTokenValue("");
        List<String> fullKeys = StpUtil.searchTokenValue("", 0, -1, false);
        List<OnlineUserVO> sessions = new ArrayList<>();
        for (String fullKey : fullKeys) {
            if (!fullKey.startsWith(tokenKeyPrefix)) {
                continue;
            }
            String tokenValue = fullKey.substring(tokenKeyPrefix.length());
            if (tokenValue.isEmpty()) {
                continue;
            }
            Object loginId = StpUtil.getLoginIdByToken(tokenValue);
            if (loginId == null) {
                continue;
            }
            long userId;
            try {
                userId = Long.parseLong(loginId.toString());
            } catch (NumberFormatException e) {
                continue;
            }
            OnlineUserVO vo = new OnlineUserVO();
            vo.setUserId(userId);
            vo.setDevice(StpUtil.getLoginDeviceByToken(tokenValue));
            vo.setTokenTimeout(StpUtil.getTokenTimeout(tokenValue) / 1000);
            sessions.add(vo);
        }

        // 2. 批量联查用户信息
        Set<Long> userIds = sessions.stream().map(OnlineUserVO::getUserId).collect(Collectors.toSet());
        if (!userIds.isEmpty()) {
            Map<Long, SysUser> userMap = userMapper.selectByIds(userIds).stream()
                    .collect(Collectors.toMap(SysUser::getId, Function.identity()));
            for (OnlineUserVO vo : sessions) {
                SysUser u = userMap.get(vo.getUserId());
                if (u != null) {
                    vo.setUsername(u.getUsername());
                    vo.setNickname(u.getNickname());
                }
            }
        }

        // 3. keyword 过滤（用户名/昵称）
        if (StringUtils.hasText(keyword)) {
            String kw = keyword.trim().toLowerCase();
            sessions = sessions.stream()
                    .filter(v -> (v.getUsername() != null && v.getUsername().toLowerCase().contains(kw))
                            || (v.getNickname() != null && v.getNickname().toLowerCase().contains(kw)))
                    .toList();
        }

        // 4. 按 userId 排序 + 内存分页（同一用户多端登录会产生多条会话）
        sessions.sort((a, b) -> Long.compare(a.getUserId(), b.getUserId()));
        long current = page.safeCurrent();
        long size = page.safeSize();
        Page<OnlineUserVO> result = new Page<>(current, size, sessions.size());
        int from = (int) Math.max(0, (current - 1) * size);
        if (from < sessions.size()) {
            result.setRecords(sessions.subList(from, (int) Math.min(from + size, sessions.size())));
        }
        return Result.success(result);
    }

    @Operation(summary = "踢人下线", description = "force logout target user session")
    @PostMapping("/kickout/{userId}")
    @SaCheckPermission("auth:kickout")
    @OperationLog(module = "在线管理", operationType = "update", description = "在线管理踢人下线")
    public Result<Void> kickout(@PathVariable Long userId) {
        userService.kickout(userId);
        return Result.success();
    }
}