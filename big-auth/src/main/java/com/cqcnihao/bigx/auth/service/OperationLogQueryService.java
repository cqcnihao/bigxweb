package com.cqcnihao.bigx.auth.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.cqcnihao.bigx.common.dto.PageDTO;
import com.cqcnihao.bigx.web.common.entity.OperationLogEntity;

/**
 * 操作日志查询服务（读侧）。
 * 写侧在 big-web-common 的 OperationLogService（切面异步落库），本服务只读、无删除——
 * 审计数据保轨迹，与登录日志同一原则。
 */
public interface OperationLogQueryService {

    /** 分页查询：keyword 模糊匹配 URI/描述，module/operationType/responseStatus 精确过滤，时间范围可选 */
    IPage<OperationLogEntity> page(PageDTO page, String keyword, String module,
                                   String operationType, String responseStatus,
                                   String beginTime, String endTime);
}
