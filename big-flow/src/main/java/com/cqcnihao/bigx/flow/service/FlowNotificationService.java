package com.cqcnihao.bigx.flow.service;

/**
 * 流程通知服务接口
 * 统一管理流程相关的通知发送
 *
 * @author bigweb
 */
public interface FlowNotificationService {

    /**
     * 发送超时提醒
     *
     * @param assignee    办理人
     * @param taskName    任务名称
     * @param elapsedHours 已耗时小时数
     * @param isTimeout   是否已超时
     * @param flowInstanceId 关联流程实例ID（可为null）
     * @param taskId         关联任务ID（可为null）
     */
    void sendTimeoutReminder(String assignee, String taskName, long elapsedHours, boolean isTimeout,
                             Long flowInstanceId, String taskId);

    /**
     * 发送催办通知
     *
     * @param assignee   办理人
     * @param taskName   任务名称
     * @param urgerName  催办人姓名
     * @param message    催办消息
     * @param flowInstanceId 关联流程实例ID（可为null）
     * @param taskId         关联任务ID（可为null）
     */
    void sendUrgeNotification(String assignee, String taskName, String urgerName, String message,
                              Long flowInstanceId, String taskId);

    /**
     * 发送抄送通知
     *
     * @param recipients 接收人列表（逗号分隔）
     * @param taskName   任务名称
     * @param instanceTitle 流程标题
     * @param senderName 发送人姓名
     * @param flowInstanceId 关联流程实例ID（可为null）
     * @param taskId         关联任务ID（可为null）
     */
    void sendCcNotification(String recipients, String taskName, String instanceTitle, String senderName,
                            Long flowInstanceId, String taskId);

    /**
     * 发送审批结果通知
     *
     * @param startUserId 流程发起人ID
     * @param instanceTitle 流程标题
     * @param action      审批动作
     * @param assigneeName 审批人姓名
     * @param comment     审批意见
     * @param flowInstanceId 关联流程实例ID（可为null）
     * @param taskId         关联任务ID（可为null）
     */
    void sendApprovalResultNotification(Long startUserId, String instanceTitle,
                                         String action, String assigneeName, String comment,
                                         Long flowInstanceId, String taskId);

    /**
     * 通用通知发送（用于 SLA 告警等场景）
     *
     * @param recipientUserId 接收人用户ID
     * @param title          通知标题
     * @param content        通知内容
     */
    void sendNotification(String recipientUserId, String title, String content);
}
