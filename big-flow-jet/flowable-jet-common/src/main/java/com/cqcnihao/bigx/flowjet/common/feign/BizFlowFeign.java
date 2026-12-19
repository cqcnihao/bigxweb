package com.cqcnihao.bigx.flowjet.common.feign;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

import java.util.Map;

/**
 * 业务系统回调契约（Feign 版）。接入方可直接用它替代 JDK HttpClient outbox 投递，
 * 事件体用 Map 解耦双端 DTO；签名头与服务端 JetProperties 默认值一致。
 */
@FeignClient(
        name = "${flowable-jet.feign.name:flowable-jet-client}",
        url = "${flowable-jet.client-base-url:}"
)
public interface BizFlowFeign {

    @PostMapping(
            value = "${flowable-jet.client-event-path:/flow-jet/client/events}",
            consumes = MediaType.APPLICATION_JSON_VALUE
    )
    void send(
            @RequestBody Map<String, Object> event,
            @RequestHeader(value = "${flowable-jet.timestamp-header:X-Jet-Timestamp}", required = false) String timestamp,
            @RequestHeader(value = "${flowable-jet.signature-header:X-Jet-Sign}", required = false) String signature,
            @RequestHeader(value = "X-Jet-Event-Id", required = false) String eventId
    );

    /** 与 send(Map) 同地址；直接发送签名时使用的 JSON 原文，保证 HMAC 验签字节一致。 */
    @PostMapping(
            value = "${flowable-jet.client-event-path:/flow-jet/client/events}",
            consumes = MediaType.APPLICATION_JSON_VALUE
    )
    void sendRaw(
            @RequestBody String body,
            @RequestHeader(value = "${flowable-jet.timestamp-header:X-Jet-Timestamp}", required = false) String timestamp,
            @RequestHeader(value = "${flowable-jet.signature-header:X-Jet-Sign}", required = false) String signature,
            @RequestHeader(value = "X-Jet-Event-Id", required = false) String eventId
    );
}
