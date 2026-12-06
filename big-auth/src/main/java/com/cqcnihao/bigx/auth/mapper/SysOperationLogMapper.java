package com.cqcnihao.bigx.auth.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cqcnihao.bigx.web.common.entity.OperationLogEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * 操作日志审计表 Mapper（实体在 big-web-common，auth 侧只读查询，不提供写入/删除）。
 * 写侧唯一入口是 web-common 的 OperationLogService（切面异步落库）。
 */
@Mapper
public interface SysOperationLogMapper extends BaseMapper<OperationLogEntity> {
}
