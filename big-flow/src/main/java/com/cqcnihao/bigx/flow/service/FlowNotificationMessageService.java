package com.cqcnihao.bigx.flow.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.repository.IRepository;
import com.cqcnihao.bigx.flow.entity.FlowNotification;

/**
 * 消息中心服务（历史通知查询）
 *
 * @author bigweb
 */
public interface FlowNotificationMessageService extends IRepository<FlowNotification> {

    /**
     * 分页查询用户通知
     *
     * @param userId   用户ID
     * @param pageNum  页码
     * @param pageSize 每页大小
     * @param type     通知类型（可选）
     * @return 分页结果
     */
    IPage<FlowNotification> pageByUser(String userId, int pageNum, int pageSize, String type);

    /**
     * 标记通知为已读
     *
     * @param notificationId 通知ID
     * @param userId         用户ID（防止越权）
     */
    void markRead(Long notificationId, String userId);

    /**
     * 标记所有通知为已读
     *
     * @param userId 用户ID
     */
    void markAllRead(String userId);

    /**
     * 获取未读通知数量
     *
     * @param userId 用户ID
     * @return 未读数
     */
    long countUnread(String userId);

    /**
     * 保存一条通知记录（供 NotificationDispatcher 调用）
     *
     * @param notification 通知实体
     */
    void saveNotification(FlowNotification notification);

    /**
     * 删除通知（仅允许删除自己的）
     *
     * @param notificationId 通知ID
     * @param userId         用户ID（防止越权）
     */
    void deleteNotification(Long notificationId, String userId);
}
