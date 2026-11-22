package com.cqcnihao.bigx.flow.notification;

import tools.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArraySet;

/**
 * SSE 事件发布器
 * <p>
 * 管理 SSE 连接，向前端实时推送事件。
 *
 * @author bigweb
 */
@Slf4j
@Component
public class SseEventPublisher {

    /** userId -> SseEmitter 集合 */
    private final Map<String, CopyOnWriteArraySet<SseEmitter>> emitters = new ConcurrentHashMap<>();

    @Autowired
    private ObjectMapper objectMapper;

    /**
     * 注册 SSE 连接
     */
    public SseEmitter register(String userId) {
        SseEmitter emitter = new SseEmitter(30 * 60 * 1000L); // 30 分钟超时

        emitters.computeIfAbsent(userId, k -> new CopyOnWriteArraySet<>()).add(emitter);

        emitter.onCompletion(() -> removeEmitter(userId, emitter));
        emitter.onTimeout(() -> removeEmitter(userId, emitter));
        emitter.onError(e -> removeEmitter(userId, emitter));

        log.debug("SSE连接建立: userId={}, 当前连接数={}", userId, getConnectionCount());
        return emitter;
    }

    /**
     * 发布事件到指定用户
     */
    public void publish(String userId, String eventName, Object data) {
        CopyOnWriteArraySet<SseEmitter> userEmitters = emitters.get(userId);
        if (userEmitters == null || userEmitters.isEmpty()) {
            return;
        }

        String jsonData;
        try {
            jsonData = objectMapper.writeValueAsString(data);
        } catch (Exception e) {
            log.error("序列化SSE数据失败", e);
            return;
        }

        for (SseEmitter emitter : userEmitters) {
            try {
                emitter.send(SseEmitter.event()
                        .name(eventName)
                        .data(jsonData));
            } catch (IOException e) {
                removeEmitter(userId, emitter);
            }
        }
    }

    /**
     * 发布广播事件到所有用户
     */
    public void broadcast(String eventName, Object data) {
        emitters.keySet().forEach(userId -> publish(userId, eventName, data));
    }

    /**
     * 获取当前连接数
     */
    public int getConnectionCount() {
        return emitters.values().stream().mapToInt(CopyOnWriteArraySet::size).sum();
    }

    private void removeEmitter(String userId, SseEmitter emitter) {
        CopyOnWriteArraySet<SseEmitter> userEmitters = emitters.get(userId);
        if (userEmitters != null) {
            userEmitters.remove(emitter);
            if (userEmitters.isEmpty()) {
                emitters.remove(userId);
            }
        }
        try {
            emitter.complete();
        } catch (Exception ignored) {
        }
        log.debug("SSE连接断开: userId={}, 剩余连接数={}", userId, getConnectionCount());
    }
}
