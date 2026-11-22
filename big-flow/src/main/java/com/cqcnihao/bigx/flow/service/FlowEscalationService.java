package com.cqcnihao.bigx.flow.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.cqcnihao.bigx.flow.entity.FlowEscalation;

/**
 * 自动升级服务接口
 * 
 * @author bigweb
 */
public interface FlowEscalationService {

    /**
     * 分页查询升级规则
     */
    IPage<FlowEscalation> page(int pageNum, int pageSize, String keyword, Integer status);

    /**
     * 根据ID查询升级规则
     */
    FlowEscalation getById(Long id);

    /**
     * 创建升级规则
     */
    Long create(FlowEscalation escalation, Long userId, String userName);

    /**
     * 更新升级规则
     */
    void update(FlowEscalation escalation);

    /**
     * 删除升级规则
     */
    void delete(Long id);

    /**
     * 启用/禁用升级规则
     */
    void toggleStatus(Long id, Integer status);

    /**
     * 执行升级检查（定时任务调用）
     */
    void checkAndExecuteEscalation();
}
