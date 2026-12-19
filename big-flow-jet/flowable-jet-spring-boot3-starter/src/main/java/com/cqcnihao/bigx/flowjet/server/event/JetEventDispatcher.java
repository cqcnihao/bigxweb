package com.cqcnihao.bigx.flowjet.server.event;

import com.cqcnihao.bigx.flowjet.server.JetProperties;
import com.cqcnihao.bigx.flowjet.server.support.JetHmac;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;

/** outbox 投递器：失败按指数退避重投，超次进死信；全程可查询补偿。 */
@Slf4j
public class JetEventDispatcher {

    private final JetProperties properties;
    private final JetOutboxStore store;
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(3)).build();
    private volatile boolean warnedNoTarget;

    public JetEventDispatcher(JetProperties properties, JetOutboxStore store) {
        this.properties = properties;
        this.store = store;
    }

    @Scheduled(fixedDelayString = "${flowable-jet.dispatch-interval-millis:1000}")
    public void dispatch() {
        List<JetOutboxStore.OutboxRow> rows = store.poll(properties.getDispatchBatchSize());
        if (rows.isEmpty()) {
            return;
        }
        String base = properties.getClientBaseUrl();
        boolean hasTarget = rows.stream().anyMatch(r -> r.targetUrl() != null && !r.targetUrl().isBlank());
        if ((base == null || base.isBlank()) && !hasTarget) {
            rows.forEach(r -> store.release(r.id()));
            if (!warnedNoTarget) {
                warnedNoTarget = true;
                log.warn("[flow-jet] client-base-url 未配置，事件只落 outbox 不投递");
            }
            return;
        }
        warnedNoTarget = false;
        for (JetOutboxStore.OutboxRow row : rows) {
            // 事件自带 target_url 时优先，兼容多客户端；为空再回退全局配置
            String target = row.targetUrl();
            if (target == null || target.isBlank()) {
                target = base;
            }
            if (target == null || target.isBlank()) {
                store.release(row.id());
                continue;
            }
            deliver(row, target);
        }
    }

    private void deliver(JetOutboxStore.OutboxRow row, String base) {
        int attempts = row.attempts() + 1;
        String timestamp = String.valueOf(System.currentTimeMillis());
        String url = base.endsWith("/") ? base.substring(0, base.length() - 1) : base;
        String path = properties.getClientEventPath();
        if (path == null || path.isBlank()) {
            path = "/flow-jet/client/events";
        }
        // base 去掉尾部斜杠后直接拼接 path，若 path 没前导斜杠会拼出错误 URL
        if (!path.startsWith("/")) {
            path = "/" + path;
        }
        url += path;
        try {
            String signature = properties.isHmacEnabled()
                    ? JetHmac.sign(properties.getHmacSecret(), timestamp, row.payload()) : "";
            String timestampHeader = properties.getTimestampHeader();
            if (timestampHeader == null || timestampHeader.isBlank()) {
                timestampHeader = "X-Jet-Timestamp";
            }
            String signatureHeader = properties.getSignatureHeader();
            if (signatureHeader == null || signatureHeader.isBlank()) {
                signatureHeader = "X-Jet-Sign";
            }
            HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(5))
                    .header("Content-Type", "application/json")
                    .header(timestampHeader, timestamp)
                    .header(signatureHeader, signature)
                    .header("X-Jet-Event-Id", row.eventId())
                    .POST(HttpRequest.BodyPublishers.ofString(row.payload(), StandardCharsets.UTF_8));
            HttpResponse<String> response = httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() >= 200 && response.statusCode() < 300) {
                store.success(row.id());
                return;
            }
            fail(row, attempts, "HTTP " + response.statusCode());
        } catch (Exception e) {
            fail(row, attempts, e.getClass().getSimpleName() + ": " + e.getMessage());
        }
    }

    private void fail(JetOutboxStore.OutboxRow row, int attempts, String error) {
        if (attempts >= Math.max(1, properties.getMaxAttempts())) {
            store.dead(row.id(), attempts, error);
            log.warn("[flow-jet] 事件 {} 投递 {} 次后进入死信: {}", row.eventId(), attempts, error);
            return;
        }
        long baseMillis = Math.max(0, properties.getRetryBaseMillis());
        long maxMillis = Math.max(baseMillis, properties.getRetryMaxMillis());
        long factor = 1L << Math.min(Math.max(attempts - 1, 0), 20);
        long delay = baseMillis > Long.MAX_VALUE / factor
                ? maxMillis : Math.min(maxMillis, baseMillis * factor);
        store.failed(row.id(), attempts, System.currentTimeMillis() + delay, error);
    }
}
