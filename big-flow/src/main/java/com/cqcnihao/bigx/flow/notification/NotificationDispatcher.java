package com.cqcnihao.bigx.flow.notification;

import com.cqcnihao.bigx.flow.entity.FlowNotification;
import com.cqcnihao.bigx.flow.service.FlowNotificationMessageService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 通知分发器
 * <p>
 * 根据配置的通知渠道列表，自动分发通知到所有已启用的渠道。
 * 同时推送 SSE 实时事件给前端。
 *
 * @author bigweb
 */
@Slf4j
@Component
public class NotificationDispatcher {

    private final Map<String, NotificationChannel> channels;

    @Autowired
    private SseEventPublisher sseEventPublisher;

    @Autowired
    private FlowNotificationMessageService notificationMessageService;

    @Autowired
    public NotificationDispatcher(List<NotificationChannel> channelList) {
        this.channels = channelList.stream()
                .collect(Collectors.toMap(NotificationChannel::channelType, Function.identity()));
        log.info("通知渠道已注册: {}", channels.keySet());
    }

    /**
     * 向指定用户发送通知（遍历所有已启用渠道）
     */
    public void dispatch(String receiverUserId, String title, String content, String link) {
        dispatch(receiverUserId, title, content, link, "system", null, null);
    }

    /**
     * 向指定用户发送通知（带类型和关联信息）
     *
     * @param receiverUserId 接收人用户ID
     * @param title          通知标题
     * @param content        通知内容
     * @param link           跳转链接
     * @param type           通知类型：timeout/urge/cc/approval/sla/system
     * @param flowInstanceId 关联流程实例ID（可为null）
     * @param taskId         关联任务ID（可为null）
     */
    public void dispatch(String receiverUserId, String title, String content, String link,
                          String type, Long flowInstanceId, String taskId) {
        // 0. 持久化到消息中心（离线可查）
        persistNotification(receiverUserId, title, content, type, link, flowInstanceId, taskId);

        // 1. 通过各渠道发送
        channels.values().stream()
                .filter(NotificationChannel::isEnabled)
                .forEach(channel -> {
                    try {
                        channel.send(receiverUserId, title, content, link);
                    } catch (Exception e) {
                        log.error("通知发送失败: channel={}, userId={}", channel.channelType(), receiverUserId, e);
                    }
                });

        // 2. SSE 实时推送
        try {
            sseEventPublisher.publish(receiverUserId, "notification", Map.of(
                    "title", title,
                    "content", content,
                    "link", link != null ? link : ""
            ));
        } catch (Exception e) {
            log.debug("SSE推送失败（用户可能未连接）: userId={}", receiverUserId);
        }
    }

    /**
     * 向指定用户发送通知（仅指定渠道）
     */
    public void dispatch(String receiverUserId, String title, String content, String link, List<String> channelTypes) {
        dispatch(receiverUserId, title, content, link, channelTypes, "system", null, null);
    }

    /**
     * 向指定用户发送通知（指定渠道 + 类型信息）
     */
    public void dispatch(String receiverUserId, String title, String content, String link,
                          List<String> channelTypes, String type, Long flowInstanceId, String taskId) {
        // 0. 持久化到消息中心
        persistNotification(receiverUserId, title, content, type, link, flowInstanceId, taskId);

        channelTypes.stream()
                .map(channels::get)
                .filter(ch -> ch != null && ch.isEnabled())
                .forEach(channel -> {
                    try {
                        channel.send(receiverUserId, title, content, link);
                    } catch (Exception e) {
                        log.error("通知发送失败: channel={}, userId={}", channel.channelType(), receiverUserId, e);
                    }
                });

        // 同样推送 SSE
        try {
            sseEventPublisher.publish(receiverUserId, "notification", Map.of(
                    "title", title,
                    "content", content,
                    "link", link != null ? link : ""
            ));
        } catch (Exception e) {
            log.debug("SSE推送失败: userId={}", receiverUserId);
        }
    }

    /**
     * 持久化通知记录到消息中心
     */
    private void persistNotification(String receiverUserId, String title, String content,
                                     String type, String link, Long flowInstanceId, String taskId) {
        try {
            FlowNotification notification = new FlowNotification()
                    .setReceiverUserId(receiverUserId)
                    .setTitle(title)
                    .setContent(content)
                    .setType(type != null ? type : "system")
                    .setLink(link)
                    .setFlowInstanceId(flowInstanceId)
                    .setTaskId(taskId);
            notificationMessageService.saveNotification(notification);
        } catch (Exception e) {
            log.debug("持久化通知记录失败（非致命）: userId={}", receiverUserId, e);
        }
    }
}
