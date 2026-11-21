package com.cqcnihao.bigx.auth.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cqcnihao.bigx.auth.dto.LoginLogVO;
import com.cqcnihao.bigx.auth.entity.SysLoginLog;
import com.cqcnihao.bigx.auth.mapper.SysLoginLogMapper;
import com.cqcnihao.bigx.auth.service.LoginLogService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.List;

/**
 * 登录审计日志实现：查询按 login_time 倒序；写侧埋点在 AuthServiceImpl（失败不影响登录主流程）
 */
@Service
@RequiredArgsConstructor
public class LoginLogServiceImpl implements LoginLogService {

    private final SysLoginLogMapper loginLogMapper;

    @Override
    public IPage<LoginLogVO> page(long current, long size, String username, Integer loginStatus) {
        LambdaQueryWrapper<SysLoginLog> wrapper = new LambdaQueryWrapper<SysLoginLog>()
                .like(StringUtils.hasText(username), SysLoginLog::getUsername, username)
                .eq(loginStatus != null, SysLoginLog::getLoginStatus, loginStatus)
                .orderByDesc(SysLoginLog::getLoginTime)
                .orderByDesc(SysLoginLog::getId);
        Page<SysLoginLog> page = loginLogMapper.selectPage(new Page<>(current, size), wrapper);
        List<LoginLogVO> vos = page.getRecords().stream().map(this::toVO).toList();
        Page<LoginLogVO> result = new Page<>(page.getCurrent(), page.getSize(), page.getTotal());
        result.setRecords(vos);
        return result;
    }

    private LoginLogVO toVO(SysLoginLog log) {
        LoginLogVO vo = new LoginLogVO();
        vo.setId(log.getId());
        vo.setUserId(log.getUserId());
        vo.setUsername(log.getUsername());
        vo.setLoginStatus(log.getLoginStatus());
        vo.setFailReason(log.getFailReason());
        vo.setLoginIp(log.getLoginIp());
        vo.setLoginLocation(log.getLoginLocation());
        vo.setUserAgent(log.getUserAgent());
        vo.setLoginTime(log.getLoginTime());
        return vo;
    }
}