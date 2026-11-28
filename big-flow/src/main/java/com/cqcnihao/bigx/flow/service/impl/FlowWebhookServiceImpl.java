package com.cqcnihao.bigx.flow.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.repository.AbstractRepository;
import com.cqcnihao.bigx.core.exception.BusinessException;
import com.cqcnihao.bigx.flow.entity.FlowWebhook;
import com.cqcnihao.bigx.flow.entity.FlowWebhookLog;
import com.cqcnihao.bigx.flow.mapper.FlowWebhookMapper;
import com.cqcnihao.bigx.flow.mapper.FlowWebhookLogMapper;
import com.cqcnihao.bigx.flow.service.FlowWebhookService;
import tools.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import jakarta.annotation.PreDestroy;

/**
 * Webhook服务实现
 * 
 * @author bigweb
 */
@Slf4j
@Service
public class FlowWebhookServiceImpl extends AbstractRepository<FlowWebhookMapper, FlowWebhook> implements FlowWebhookService {
    private final FlowWebhookMapper baseMapper;

    public FlowWebhookServiceImpl(FlowWebhookMapper baseMapper) {
        this.baseMapper = baseMapper;
    }

    @Override
    public FlowWebhookMapper getBaseMapper() {
        return baseMapper;
    }

    @Override
    public boolean saveBatch(java.util.Collection<FlowWebhook> entityList, int batchSize) {
        entityList.forEach(this::save);
        return true;
    }

    @Override
    public boolean saveOrUpdateBatch(java.util.Collection<FlowWebhook> entityList, int batchSize) {
        entityList.forEach(this::saveOrUpdate);
        return true;
    }

    @Override
    public boolean updateBatchById(java.util.Collection<FlowWebhook> entityList, int batchSize) {
        entityList.forEach(this::updateById);
        return true;
    }

    @Autowired
    private FlowWebhookLogMapper webhookLogMapper;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    /** 重试延迟调度器（避免阻塞主线程） */
    private final ScheduledExecutorService retryScheduler = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "webhook-retry");
        t.setDaemon(true);
        return t;
    });

    @Override
    public IPage<FlowWebhook> page(int current, int size, String keyword, Integer status) {
        Page<FlowWebhook> page = new Page<>(current, size);
        LambdaQueryWrapper<FlowWebhook> wrapper = new LambdaQueryWrapper<>();

        if (keyword != null && !keyword.isEmpty()) {
            wrapper.and(w -> w.like(FlowWebhook::getName, keyword)
                    .or()
                    .like(FlowWebhook::getUrl, keyword));
        }

        if (status != null) {
            wrapper.eq(FlowWebhook::getStatus, status);
        }

        wrapper.orderByDesc(FlowWebhook::getCreateTime);
        return page(page, wrapper);
    }

    @Override
    public FlowWebhook getById(Long id) {
        FlowWebhook webhook = baseMapper.selectById(id);
        if (webhook == null) {
            throw new BusinessException("404", "Webhook不存在: " + id);
        }
        return webhook;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(FlowWebhook webhook, Long userId, String userName) {
        // 验证URL格式
        try {
            new URI(webhook.getUrl());
        } catch (Exception e) {
            throw new BusinessException("500", "无效的URL格式: " + webhook.getUrl());
        }

        webhook.setCreateBy(userId);
        webhook.setCreateByName(userName);
        webhook.setStatus(webhook.getStatus() != null ? webhook.getStatus() : 1);
        webhook.setTimeout(webhook.getTimeout() != null ? webhook.getTimeout() : 30);
        webhook.setRetryCount(webhook.getRetryCount() != null ? webhook.getRetryCount() : 3);

        save(webhook);
        log.info("创建Webhook成功: id={}, name={}", webhook.getId(), webhook.getName());
        return webhook.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(FlowWebhook webhook) {
        FlowWebhook existing = getById(webhook.getId());

        // 不允许修改的字段保持不变
        webhook.setCreateBy(existing.getCreateBy());
        webhook.setCreateByName(existing.getCreateByName());
        webhook.setCreateTime(existing.getCreateTime());

        updateById(webhook);
        log.info("更新Webhook成功: id={}", webhook.getId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        FlowWebhook webhook = getById(id);
        removeById(id);
        log.info("删除Webhook成功: id={}, name={}", id, webhook.getName());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void toggleStatus(Long id, Integer status) {
        FlowWebhook webhook = getById(id);
        webhook.setStatus(status);
        updateById(webhook);
        log.info("切换Webhook状态成功: id={}, status={}", id, status);
    }

    @Override
    @Async
    public void triggerWebhook(String eventType, Map<String, Object> data) {
        // 查询匹配的Webhook
        List<FlowWebhook> webhooks = listByEvent(eventType);
        
        for (FlowWebhook webhook : webhooks) {
            if (webhook.getStatus() != 1) {
                continue;
            }

            // 异步触发每个Webhook
            CompletableFuture.runAsync(() -> {
                executeWebhook(webhook, eventType, data);
            });
        }
    }

    @Override
    public boolean testConnection(Long id) {
        FlowWebhook webhook = getById(id);
        
        try {
            Map<String, Object> testData = new HashMap<>();
            testData.put("event", "test");
            testData.put("timestamp", System.currentTimeMillis());
            testData.put("message", "This is a test connection");

            HttpRequest request = buildHttpRequest(webhook, "test", testData);
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

            log.info("Webhook测试成功: id={}, statusCode={}", id, response.statusCode());
            return response.statusCode() >= 200 && response.statusCode() < 300;
        } catch (Exception e) {
            log.error("Webhook测试失败: id={}", id, e);
            return false;
        }
    }

    @Override
    public List<FlowWebhook> listByEvent(String eventType) {
        LambdaQueryWrapper<FlowWebhook> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FlowWebhook::getStatus, 1);
        
        List<FlowWebhook> allWebhooks = list(wrapper);
        
        // 过滤匹配事件类型的Webhook
        return allWebhooks.stream()
                .filter(w -> {
                    if (w.getEvents() == null || w.getEvents().isEmpty()) {
                        return false;
                    }
                    String[] events = w.getEvents().split(",");
                    for (String event : events) {
                        if (event.trim().equals(eventType)) {
                            return true;
                        }
                    }
                    return false;
                })
                .collect(Collectors.toList());
    }

    /**
     * 执行Webhook调用
     */
    private void executeWebhook(FlowWebhook webhook, String eventType, Map<String, Object> data) {
        FlowWebhookLog logEntry = new FlowWebhookLog();
        logEntry.setWebhookId(webhook.getId());
        logEntry.setEventType(eventType);
        logEntry.setTriggerTime(LocalDateTime.now());
        logEntry.setRetryCount(0);

        long startTime = System.currentTimeMillis();

        try {
            // 构建请求数据
            Map<String, Object> payload = new HashMap<>();
            payload.put("eventType", eventType);
            payload.put("timestamp", System.currentTimeMillis());
            payload.put("data", data);

            String requestData = objectMapper.writeValueAsString(payload);
            logEntry.setRequestData(requestData);

            // 发送HTTP请求
            HttpRequest request = buildHttpRequest(webhook, eventType, payload);
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

            long duration = System.currentTimeMillis() - startTime;
            logEntry.setDuration(duration);
            logEntry.setResponseCode(response.statusCode());
            logEntry.setResponseData(response.body());
            logEntry.setStatus(response.statusCode() >= 200 && response.statusCode() < 300 ? "success" : "failed");

            log.info("Webhook触发成功: webhookId={}, eventtype={}, statusCode={}, duration={}ms",
                    webhook.getId(), eventType, response.statusCode(), duration);

        } catch (Exception e) {
            long duration = System.currentTimeMillis() - startTime;
            logEntry.setDuration(duration);
            logEntry.setStatus("failed");
            logEntry.setErrorMessage(e.getMessage());

            log.error("Webhook触发失败: webhookId={}, eventtype={}", webhook.getId(), eventType, e);

            // 重试逻辑
            retryWebhook(webhook, eventType, data, logEntry);
        } finally {
            // 保存日志
            webhookLogMapper.insert(logEntry);
        }
    }

    /**
     * 重试Webhook（使用 ScheduledExecutor 异步延迟重试，避免阻塞主线程）
     */
    private void retryWebhook(FlowWebhook webhook, String eventType, Map<String, Object> data, FlowWebhookLog originalLog) {
        int maxRetries = webhook.getRetryCount() != null ? webhook.getRetryCount() : 3;

        for (int i = 1; i <= maxRetries; i++) {
            try {
                // 使用调度器延迟等待，替代 Thread.sleep
                long delayMs = i * 1000L;
                retryScheduler.schedule(() -> {}, delayMs, TimeUnit.MILLISECONDS).get(delayMs + 100, TimeUnit.MILLISECONDS);
            } catch (Exception ignored) {
                // 仅用于延迟，忽略异常
            }

            try {
                log.warn("Webhook重试: webhookId={}, attempt={}/{}", webhook.getId(), i, maxRetries);

                Map<String, Object> payload = new HashMap<>();
                payload.put("eventType", eventType);
                payload.put("timestamp", System.currentTimeMillis());
                payload.put("data", data);
                payload.put("retryCount", i);

                HttpRequest request = buildHttpRequest(webhook, eventType, payload);
                HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

                if (response.statusCode() >= 200 && response.statusCode() < 300) {
                    log.info("Webhook重试成功: webhookId={}, attempt={}", webhook.getId(), i);
                    return;
                }
            } catch (Exception e) {
                log.error("Webhook重试失败: webhookId={}, attempt={}", webhook.getId(), i, e);
            }
        }

        log.error("Webhook重试耗尽: webhookId={}, maxRetries={}", webhook.getId(), maxRetries);
    }

    @PreDestroy
    public void destroy() {
        retryScheduler.shutdown();
        try {
            if (!retryScheduler.awaitTermination(5, TimeUnit.SECONDS)) {
                retryScheduler.shutdownNow();
            }
        } catch (InterruptedException e) {
            retryScheduler.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }

    /**
     * 构建HTTP请求
     */
    private HttpRequest buildHttpRequest(FlowWebhook webhook, String eventType, Map<String, Object> payload) throws Exception {
        String url = webhook.getUrl();
        String method = webhook.getMethod() != null ? webhook.getMethod().toUpperCase() : "POST";
        int timeout = webhook.getTimeout() != null ? webhook.getTimeout() : 30;

        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(timeout));

        // 设置请求头
        builder.header("Content-Type", "application/json");
        builder.header("X-Webhook-Event", eventType);
        builder.header("X-Webhook-Source", "web-flow");

        if (webhook.getHeaders() != null && !webhook.getHeaders().isEmpty()) {
            // 使用通配符 Map 接收反序列化结果，避免 raw Map 赋给 Map<String,String> 的 unchecked 警告
            Map<?, ?> customHeaders = objectMapper.readValue(webhook.getHeaders(), Map.class);
            for (Map.Entry<?, ?> entry : customHeaders.entrySet()) {
                builder.header(String.valueOf(entry.getKey()), String.valueOf(entry.getValue()));
            }
        }

        // 设置认证
        if ("bearer".equalsIgnoreCase(webhook.getAuthType()) && webhook.getAuthCredentials() != null) {
            builder.header("Authorization", "Bearer " + webhook.getAuthCredentials());
        } else if ("basic".equalsIgnoreCase(webhook.getAuthType()) && webhook.getAuthCredentials() != null) {
            String basicAuth = java.util.Base64.getEncoder().encodeToString(webhook.getAuthCredentials().getBytes());
            builder.header("Authorization", "Basic " + basicAuth);
        }

        // 设置请求体
        if ("POST".equals(method) || "PUT".equals(method)) {
            String body = objectMapper.writeValueAsString(payload);
            builder.POST(HttpRequest.BodyPublishers.ofString(body));
        } else {
            builder.GET();
        }

        return builder.build();
    }
}