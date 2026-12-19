package com.cqcnihao.bigx.flowjet.client;

import com.cqcnihao.bigx.flowjet.client.support.JetHmac;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/** 接收审批状态变更事件：验签 → 幂等去重 → 回调业务 handler。 */
@Slf4j
@RestController
@ConditionalOnMissingBean(JetEventReceiverController.class)
@ConditionalOnExpression("'${flowable-jet.client.event-type:default}' != 'kafka'")
public class JetEventReceiverController {

    private final FlowJetClientProperties properties;
    private final ObjectMapper objectMapper;
    private final JetReceivedEventStore store;
    private final ObjectProvider<JetApprovalStatusHandler> handlerProvider;

    public JetEventReceiverController(FlowJetClientProperties properties, ObjectProvider<ObjectMapper> mapperProvider,
                                      JetReceivedEventStore store,
                                      ObjectProvider<JetApprovalStatusHandler> handlerProvider) {
        this.properties = properties;
        this.objectMapper = mapperProvider.getIfAvailable(ObjectMapper::new);
        this.store = store;
        this.handlerProvider = handlerProvider;
    }

    private static boolean withinWindow(long ts, long window) {
        if (window < 0) {
            return false;
        }
        try {
            long diff = Math.subtractExact(System.currentTimeMillis(), ts);
            return diff >= -window && diff <= window;
        } catch (ArithmeticException e) {
            return false;
        }
    }

    @PostMapping(path = "${flowable-jet.client.event-path:/flow-jet/client/events}")
    public ResponseEntity<Map<String, Object>> receive(@RequestBody String body, HttpServletRequest request) {
        if (properties.isHmacEnabled()) {
            String timestamp = request.getHeader(properties.getTimestampHeader());
            String signature = request.getHeader(properties.getSignatureHeader());
            long ts;
            try {
                ts = Long.parseLong(timestamp);
            } catch (Exception e) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", "invalid timestamp"));
            }
            if (!withinWindow(ts, properties.getMaxTimestampSkewMillis())
                    || !JetHmac.verify(properties.getHmacSecret(), timestamp, body, signature)) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", "invalid signature"));
            }
        }

        ApprovalStatusEvent event;
        try {
            event = objectMapper.readValue(body, ApprovalStatusEvent.class);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("message", "invalid event json"));
        }
        if (event.eventId() == null || event.eventId().isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("message", "missing eventId"));
        }
        if (!store.tryInsert(event.eventId(), event.eventType() == null ? "" : event.eventType())) {
            return ResponseEntity.ok(Map.of("success", true, "duplicate", true, "eventId", event.eventId()));
        }

        JetApprovalStatusHandler handler = handlerProvider.getIfAvailable();
        if (handler == null) {
            store.remove(event.eventId());
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(Map.of("message", "no JetApprovalStatusHandler bean"));
        }
        try {
            handler.onApprovalStatusChanged(event);
            return ResponseEntity.ok(Map.of("success", true, "duplicate", false, "eventId", event.eventId()));
        } catch (Exception e) {
            store.remove(event.eventId());
            log.error("[flow-jet-client] 事件处理失败，允许服务端重投: {}", event.eventId(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("message", "handler failed", "eventId", event.eventId()));
        }
    }
}
