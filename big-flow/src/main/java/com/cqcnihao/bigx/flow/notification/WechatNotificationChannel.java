package com.cqcnihao.bigx.flow.notification;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

/**
 * 企业微信通知渠道（对接企业微信应用消息 API）
 *
 * @author bigweb
 */
@Slf4j
@Component
public class WechatNotificationChannel implements NotificationChannel {

    @Value("${flow.notification.wechat.enabled:false}")
    private boolean enabled;

    @Value("${flow.notification.wechat.corp-id:}")
    private String corpId;

    @Value("${flow.notification.wechat.corp-secret:}")
    private String corpSecret;

    @Value("${flow.notification.wechat.agent-id:}")
    private String agentId;

    private final RestTemplate restTemplate;

    /** P1-6：改为构造注入统一配置的超时 RestTemplate，替代各自 new RestTemplate() */
    public WechatNotificationChannel(RestTemplate notificationRestTemplate) {
        this.restTemplate = notificationRestTemplate;
    }

    private static final String TOKEN_URL = "https://qyapi.weixin.qq.com/cgi-bin/gettoken?corpid=%s&corpsecret=%s";
    private static final String SEND_URL = "https://qyapi.weixin.qq.com/cgi-bin/message/send?access_token=%s";

    @Override
    public String channelType() {
        return "wechat";
    }

    @Override
    public boolean send(String receiverUserId, String title, String content, String link) {
        if (!hasConfig()) {
            log.info("[企业微信] 未配置 corpId/corpSecret/agentId，跳过发送: userId={}, title={}", receiverUserId, title);
            return false;
        }

        try {
            // 1. 获取 access_token
            String accessToken = getAccessToken();
            if (accessToken == null) {
                log.error("[企业微信] 获取 access_token 失败");
                return false;
            }

            // 2. 发送应用消息
            Map<String, Object> body = Map.of(
                    "touser", receiverUserId,
                    "msgtype", "textcard",
                    "agentid", agentId,
                    "textcard", Map.of(
                            "title", title,
                            "description", content,
                            "url", link != null ? link : ""
                    )
            );

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            HttpEntity<Map<String, Object>> request = new HttpEntity<>(body, headers);

            ResponseEntity<Map> response = restTemplate.postForEntity(
                    String.format(SEND_URL, accessToken), request, Map.class);

            Map responseBody = response.getBody();
            if (responseBody != null && Integer.valueOf(0).equals(responseBody.get("errcode"))) {
                log.info("[企业微信] 发送成功: userId={}, title={}", receiverUserId, title);
                return true;
            } else {
                log.warn("[企业微信] 发送失败: response={}", responseBody);
                return false;
            }
        } catch (Exception e) {
            log.error("[企业微信] 发送异常: userId={}, title={}", receiverUserId, title, e);
            return false;
        }
    }

    private String getAccessToken() {
        try {
            ResponseEntity<Map> response = restTemplate.getForEntity(
                    String.format(TOKEN_URL, corpId, corpSecret), Map.class);
            Map body = response.getBody();
            if (body != null && Integer.valueOf(0).equals(body.get("errcode"))) {
                return (String) body.get("access_token");
            }
            log.error("[企业微信] 获取 token 失败: {}", body);
            return null;
        } catch (Exception e) {
            log.error("[企业微信] 获取 token 异常", e);
            return null;
        }
    }

    private boolean hasConfig() {
        return !corpId.isBlank() && !corpSecret.isBlank() && !agentId.isBlank();
    }

    @Override
    public boolean isEnabled() {
        return enabled;
    }
}
