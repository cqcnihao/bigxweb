package com.cqcnihao.bigx.flow.notification;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

/**
 * 短信通知渠道（对接阿里云短信 API）
 * <p>
 * 配置环境变量 SMS_API_KEY / SMS_TEMPLATE_CODE 后即可真实发送短信。
 * 未配置时仅打印日志，不会抛出异常。
 *
 * @author bigweb
 */
@Slf4j
@Component
public class SmsNotificationChannel implements NotificationChannel {

    @Value("${flow.notification.sms.enabled:false}")
    private boolean enabled;

    @Value("${flow.notification.sms.api-url:https://dysmsapi.aliyuncs.com}")
    private String apiUrl;

    @Value("${flow.notification.sms.api-key:}")
    private String apiKey;

    @Value("${flow.notification.sms.sign-name:流程中心}")
    private String signName;

    @Value("${flow.notification.sms.template-code:}")
    private String templateCode;

    private final RestTemplate restTemplate;

    /** P1-6：改为构造注入统一配置的超时 RestTemplate，替代各自 new RestTemplate() */
    public SmsNotificationChannel(RestTemplate notificationRestTemplate) {
        this.restTemplate = notificationRestTemplate;
    }

    @Override
    public String channelType() {
        return "sms";
    }

    @Override
    public boolean send(String receiverUserId, String title, String content, String link) {
        if (!hasConfig()) {
            log.info("[短信通知] 未配置 apiKey/templateCode，跳过发送: userId={}, title={}", receiverUserId, title);
            return false;
        }

        try {
            // 阿里云短信 API：POST /SendSms
            Map<String, Object> body = Map.of(
                    "PhoneNumbers", receiverUserId,
                    "SignName", signName,
                    "TemplateCode", templateCode,
                    "TemplateParam", String.format("{\"title\":\"%s\",\"content\":\"%s\"}", title, truncate(content, 50))
            );

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            if (!apiKey.isBlank()) {
                headers.set("x-acs-accesskey-id", apiKey);
            }
            HttpEntity<Map<String, Object>> request = new HttpEntity<>(body, headers);

            ResponseEntity<Map> response = restTemplate.postForEntity(
                    apiUrl + "/SendSms", request, Map.class);

            Map responseBody = response.getBody();
            if (responseBody != null && "OK".equals(responseBody.get("Code"))) {
                log.info("[短信通知] 发送成功: userId={}, title={}", receiverUserId, title);
                return true;
            } else {
                log.warn("[短信通知] 发送失败: response={}", responseBody);
                return false;
            }
        } catch (Exception e) {
            log.error("[短信通知] 发送异常: userId={}, title={}", receiverUserId, title, e);
            return false;
        }
    }

    private String truncate(String str, int maxLen) {
        if (str == null) return "";
        return str.length() > maxLen ? str.substring(0, maxLen) + "..." : str;
    }

    private boolean hasConfig() {
        return !apiKey.isBlank() && !templateCode.isBlank();
    }

    @Override
    public boolean isEnabled() {
        return enabled;
    }
}
