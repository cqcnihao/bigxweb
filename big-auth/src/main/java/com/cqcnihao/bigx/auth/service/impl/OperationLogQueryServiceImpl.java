package com.cqcnihao.bigx.auth.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cqcnihao.bigx.auth.mapper.SysOperationLogMapper;
import com.cqcnihao.bigx.auth.service.OperationLogQueryService;
import com.cqcnihao.bigx.common.dto.PageDTO;
import com.cqcnihao.bigx.web.common.entity.OperationLogEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * 操作日志查询实现。
 * 索引使用：module/trace_id 有单列索引，create_time 排序与范围过滤走 idx_create_time；
 * keyword 走 URI/描述模糊（低频管理查询，可接受）。
 */
@Service
@RequiredArgsConstructor
public class OperationLogQueryServiceImpl implements OperationLogQueryService {

    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final SysOperationLogMapper operationLogMapper;

    @Override
    public IPage<OperationLogEntity> page(PageDTO page, String keyword, String module,
                                          String operationType, String responseStatus,
                                          String beginTime, String endTime) {
        LambdaQueryWrapper<OperationLogEntity> wrapper = new LambdaQueryWrapper<OperationLogEntity>()
                .and(StringUtils.hasText(keyword), w -> w
                        .like(OperationLogEntity::getRequestUri, keyword)
                        .or().like(OperationLogEntity::getDescription, keyword))
                .eq(StringUtils.hasText(module), OperationLogEntity::getModule, module)
                .eq(StringUtils.hasText(operationType), OperationLogEntity::getOperationType, operationType)
                .eq(StringUtils.hasText(responseStatus), OperationLogEntity::getResponseStatus, responseStatus);
        if (StringUtils.hasText(beginTime)) {
            wrapper.ge(OperationLogEntity::getCreateTime, LocalDateTime.parse(beginTime, TIME_FORMATTER));
        }
        if (StringUtils.hasText(endTime)) {
            wrapper.le(OperationLogEntity::getCreateTime, LocalDateTime.parse(endTime, TIME_FORMATTER));
        }
        return operationLogMapper.selectPage(
                new Page<>(page.safeCurrent(), page.safeSize()),
                wrapper.orderByDesc(OperationLogEntity::getCreateTime).orderByDesc(OperationLogEntity::getId));
    }
}
