package com.cqcnihao.bigx.auth.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.cqcnihao.bigx.auth.dto.LoginLogVO;

/**
 * 登录审计日志服务：写侧由 AuthServiceImpl 埋点调用，读侧供管理端分页查询
 */
public interface LoginLogService {

    /** 分页查询（username 模糊、loginStatus 精确可选过滤，按时间倒序） */
    IPage<LoginLogVO> page(long current, long size, String username, Integer loginStatus);
}