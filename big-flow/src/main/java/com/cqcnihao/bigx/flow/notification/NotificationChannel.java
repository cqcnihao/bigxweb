package com.cqcnihao.bigx.flow.notification;

/**
 * 通知渠道接口
 * <p>
 * 每种通知渠道（邮件/短信/微信/钉钉）实现此接口，
 * 通过策略模式组合使用。
 *
 * @author bigweb
 */
public interface NotificationChannel {

    /**
     * 渠道标识
     */
    String channelType();

    /**
     * 发送通知
     *
     * @param receiverUserId 接收人用户ID
     * @param title          通知标题
     * @param content        通知内容
     * @param link           跳转链接（可选）
     * @return 是否发送成功
     */
    boolean send(String receiverUserId, String title, String content, String link);

    /**
     * 渠道是否已启用
     */
    boolean isEnabled();
}
