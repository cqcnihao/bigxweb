package com.cqcnihao.bigx.flow.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.cqcnihao.bigx.flow.entity.FlowWebhook;

import java.util.List;
import java.util.Map;

/**
 * Webhook服务接口
 * 
 * @author bigweb
 */
public interface FlowWebhookService {

    /**
     * 分页查询Webhook列表
     */
    IPage<FlowWebhook> page(int pageNum, int pageSize, String keyword, Integer status);

    /**
     * 根据ID查询Webhook
     */
    FlowWebhook getById(Long id);

    /**
     * 创建Webhook
     */
    Long create(FlowWebhook webhook, Long userId, String userName);

    /**
     * 更新Webhook
     */
    void update(FlowWebhook webhook);

    /**
     * 删除Webhook
     */
    void delete(Long id);

    /**
     * 启用/禁用Webhook
     */
    void toggleStatus(Long id, Integer status);

    /**
     * 触发Webhook（异步）
     */
    void triggerWebhook(String eventType, Map<String, Object> data);

    /**
     * 测试Webhook连接
     */
    boolean testConnection(Long id);

    /**
     * 查询启用的Webhook列表（按事件类型）
     */
    List<FlowWebhook> listByEvent(String eventType);
}
