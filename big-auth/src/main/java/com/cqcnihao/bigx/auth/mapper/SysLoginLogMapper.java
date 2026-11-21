package com.cqcnihao.bigx.auth.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cqcnihao.bigx.auth.entity.SysLoginLog;
import org.apache.ibatis.annotations.Mapper;

/** 登录审计日志表 Mapper */
@Mapper
public interface SysLoginLogMapper extends BaseMapper<SysLoginLog> {
}