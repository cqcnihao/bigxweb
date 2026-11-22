package com.cqcnihao.bigx.flow.service.impl;

import com.cqcnihao.bigx.flow.notification.NotificationDispatcher;
import com.cqcnihao.bigx.flow.service.FlowNotificationService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 流程通知服务实现
 * <p>
 * 统一通知发送入口，同时通过：
 * 1. 邮件通知（JavaMailSender，需配置 spring.mail）
 * 2. 多渠道分发（NotificationDispatcher → SMS/微信/钉钉 + SSE 实时推送）
 *
 * @author bigweb
 */
@Slf4j
@Service
public class FlowNotificationServiceImpl implements FlowNotificationService {

    @Autowired(required = false)
    private JavaMailSender mailSender;

    @Autowired
    private NotificationDispatcher notificationDispatcher;

    @Autowired(required = false)
    private JdbcTemplate jdbcTemplate;

    @Value("${flow.notification.email.enabled:false}")
    private boolean emailEnabled;

    @Value("${flow.notification.email.from:flow@bigweb.com}")
    private String fromAddress;

    @Override
    public void sendTimeoutReminder(String assignee, String taskName, long elapsedHours, boolean isTimeout,
                                    Long flowInstanceId, String taskId) {
        String title = isTimeout ? "流程超时提醒" : "流程即将超时提醒";
        String message;
        if (isTimeout) {
            message = String.format("您有一个任务已超时：%s，已耗时 %d 小时，请尽快处理。", taskName, elapsedHours);
        } else {
            message = String.format("您有一个任务即将超时：%s，请尽快处理。", taskName);
        }
        doSend(assignee, title, message, "timeout", flowInstanceId, taskId);
    }

    @Override
    public void sendUrgeNotification(String assignee, String taskName, String urgerName, String urgeMessage,
                                     Long flowInstanceId, String taskId) {
        String title = "流程催办提醒";
        String message = String.format("%s 催促您尽快处理任务：%s。%s",
                urgerName, taskName, urgeMessage != null ? "\n留言：" + urgeMessage : "");
        doSend(assignee, title, message, "urge", flowInstanceId, taskId);
    }

    @Override
    public void sendCcNotification(String recipients, String taskName, String instanceTitle, String senderName,
                                   Long flowInstanceId, String taskId) {
        if (recipients == null || recipients.isEmpty()) {
            return;
        }
        String title = "流程抄送通知";
        String message = String.format("%s 将流程「%s」（节点：%s）抄送给您。",
                senderName, instanceTitle, taskName);
        String[] recipientList = recipients.split(",");
        for (String recipient : recipientList) {
            doSend(recipient.trim(), title, message, "cc", flowInstanceId, taskId);
        }
    }

    @Override
    public void sendApprovalResultNotification(Long startUserId, String instanceTitle,
                                                String action, String assigneeName, String comment,
                                                Long flowInstanceId, String taskId) {
        String actionText = switch (action) {
            case "approve" -> "已同意";
            case "reject" -> "已拒绝";
            case "transfer" -> "已转办";
            default -> action;
        };
        String title = "审批结果通知";
        String message = String.format("您发起的流程「%s」%s，审批人：%s。%s",
                instanceTitle, actionText, assigneeName,
                comment != null ? "\n意见：" + comment : "");
        String recipient = startUserId != null ? String.valueOf(startUserId) : null;
        doSend(recipient, title, message, "approval", flowInstanceId, taskId);
    }

    @Override
    public void sendNotification(String recipientUserId, String title, String content) {
        doSend(recipientUserId, title, content, "system", null, null);
    }
    
    /**
     * 统一发送通知
     * <p>
     * 1. 邮件通知（如已配置 SMTP）
     * 2. 多渠道分发（NotificationDispatcher → SMS/微信/钉钉 + SSE 实时推送）
     */
    private void doSend(String recipient, String subject, String message, String type,
                        Long flowInstanceId, String taskId) {
        // 1. 日志通知（始终输出）
        log.info("发送通知: recipient={}, subject={}", recipient, subject);

        // 2. 自动生成前端跳转链接
        String link = buildNotificationLink(type, flowInstanceId, taskId);

        // 3. 邮件通知（需配置 spring.mail）
        if (emailEnabled && mailSender != null && recipient != null) {
            String emailAddress = resolveEmailAddress(recipient);
            if (emailAddress != null) {
                try {
                    SimpleMailMessage mailMessage = new SimpleMailMessage();
                    mailMessage.setFrom(fromAddress);
                    mailMessage.setTo(emailAddress);
                    mailMessage.setSubject(subject);
                    mailMessage.setText(message);
                    mailSender.send(mailMessage);
                    log.info("邮件发送成功: to={}", emailAddress);
                } catch (Exception e) {
                    log.error("邮件发送失败: to={}, error={}", emailAddress, e.getMessage());
                }
            }
        }

        // 4. 多渠道分发（SMS/微信/钉钉 + SSE 实时推送）
        try {
            notificationDispatcher.dispatch(recipient, subject, message, link, type, flowInstanceId, taskId);
        } catch (Exception e) {
            log.debug("多渠道通知分发失败（非致命）: recipient={}", recipient, e);
        }
    }

    /**
     * 根据通知类型和关联信息自动生成前端跳转链接
     */
    private String buildNotificationLink(String type, Long flowInstanceId, String taskId) {
        if (flowInstanceId == null && taskId == null) {
            return null;
        }
        return switch (type != null ? type : "") {
            case "timeout", "urge" -> taskId != null
                    ? "/flow/task/" + taskId + "?instanceId=" + flowInstanceId
                    : "/flow/instance/" + flowInstanceId;
            case "cc" -> flowInstanceId != null
                    ? "/flow/instance/" + flowInstanceId + "/approvals"
                    : null;
            case "approval" -> flowInstanceId != null
                    ? "/flow/instance/" + flowInstanceId
                    : null;
            default -> flowInstanceId != null
                    ? "/flow/instance/" + flowInstanceId
                    : null;
        };
    }

    /**
     * 解析收件人邮箱地址
     * <p>
     * 如果 recipient 本身是邮箱地址（含@），直接返回；
     * 否则视为用户ID，从数据库查询用户邮箱。
     *
     * @param recipient 用户ID 或 邮箱地址
     * @return 邮箱地址，查不到则返回 null
     */
    private String resolveEmailAddress(String recipient) {
        if (recipient.contains("@")) {
            return recipient;
        }
        // 尝试从数据库查询用户邮箱（兼容多种常见用户表结构）
        if (jdbcTemplate != null) {
            try {
                List<String> emails = jdbcTemplate.queryForList(
                        "SELECT email FROM sys_user WHERE id = ? AND email IS NOT NULL AND email != ''",
                        String.class, recipient);
                if (!emails.isEmpty()) {
                    return emails.get(0);
                }
                // 尝试以数字ID查 username 字段
                List<String> usernames = jdbcTemplate.queryForList(
                        "SELECT username FROM sys_user WHERE id = ? AND username LIKE '%@%'",
                        String.class, recipient);
                if (!usernames.isEmpty()) {
                    return usernames.get(0);
                }
            } catch (Exception e) {
                log.debug("查询用户邮箱失败(用户可能无邮箱): userId={}", recipient);
            }
        }
        return null;
    }
}
