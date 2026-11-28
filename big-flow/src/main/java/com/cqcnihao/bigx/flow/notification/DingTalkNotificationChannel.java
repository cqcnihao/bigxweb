package com.cqcnihao.bigx.flow.notification;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

/**
 * 钉钉通知渠道（对接钉钉开放平台工作通知 API）
 *
 * @author bigweb
 */
@Slf4j
@Component
public class DingTalkNotificationChannel implements NotificationChannel {

    @Value("${flow.notification.dingtalk.enabled:false}")
    private boolean enabled;

    @Value("${flow.notification.dingtalk.app-key:}")
    private String appKey;

    @Value("${flow.notification.dingtalk.app-secret:}")
    private String appSecret;

    @Value("${flow.notification.dingtalk.agent-id:}")
    private String agentId;

    private final RestTemplate restTemplate;

    /** P1-6：改为构造注入统一配置的超时 RestTemplate，替代各自 new RestTemplate() */
    public DingTalkNotificationChannel(RestTemplate notificationRestTemplate) {
        this.restTemplate = notificationRestTemplate;
    }

    private static final String TOKEN_URL = "https://oapi.dingtalk.com/gettoken?appkey=%s&appsecret=%s";
    private static final String SEND_URL = "https://oapi.dingtalk.com/topapi/message/corpconversation/asyncsend_v2?access_token=%s";

    @Override
    public String channelType() {
        return "dingtalk";
    }

    @Override
    public boolean send(String receiverUserId, String title, String content, String link) {
        if (!hasConfig()) {
            log.info("[钉钉通知] 未配置 appKey/appSecret/agentId，跳过发送: userId={}, title={}", receiverUserId, title);
            return false;
        }

        try {
            // 1. 获取 access_token
            String accessToken = getAccessToken();
            if (accessToken == null) {
                log.error("[钉钉通知] 获取 access_token 失败");
                return false;
            }

            // 2. 发送工作通知
            Map<String, Object> msg = Map.of(
                    "msgtype", "markdown",
                    "markdown", Map.of(
                            "title", title,
                            "text", content + (link != null ? "\n\n[查看详情](" + link + ")" : "")
                    )
            );
            Map<String, Object> body = Map.of(
                    "agent_id", agentId,
                    "userid_list", receiverUserId,
                    "msg", msg
            );

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            HttpEntity<Map<String, Object>> request = new HttpEntity<>(body, headers);

            ResponseEntity<Map> response = restTemplate.postForEntity(
                    String.format(SEND_URL, accessToken), request, Map.class);

            Map responseBody = response.getBody();
            if (responseBody != null && Integer.valueOf(0).equals(responseBody.get("errcode"))) {
                log.info("[钉钉通知] 发送成功: userId={}, title={}", receiverUserId, title);
                return true;
            } else {
                log.warn("[钉钉通知] 发送失败: response={}", responseBody);
                return false;
            }
        } catch (Exception e) {
            log.error("[钉钉通知] 发送异常: userId={}, title={}", receiverUserId, title, e);
            return false;
        }
    }

    private String getAccessToken() {
        try {
            ResponseEntity<Map> response = restTemplate.getForEntity(
                    String.format(TOKEN_URL, appKey, appSecret), Map.class);
            Map body = response.getBody();
            if (body != null && Integer.valueOf(0).equals(body.get("errcode"))) {
                return (String) body.get("access_token");
            }
            log.error("[钉钉] 获取 token 失败: {}", body);
            return null;
        } catch (Exception e) {
            log.error("[钉钉] 获取 token 异常", e);
            return null;
        }
    }

    private boolean hasConfig() {
        return !appKey.isBlank() && !appSecret.isBlank() && !agentId.isBlank();
    }

    @Override
    public boolean isEnabled() {
        return enabled;
    }
}
