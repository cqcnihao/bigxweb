package com.cqcnihao.bigx.flow.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

import jakarta.annotation.PreDestroy;

/**
 * SSE 连接管理器
 * 负责管理所有用户的 SSE 连接，提供心跳检测和自动重连支持
 * 
 * @author bigweb
 */
@Slf4j
@Service
public class SseConnectionManager {

    /**
     * 存储所有活跃的 SSE 连接
     * Key: userId, Value: SseEmitter
     */
    private final Map<String, SseEmitter> connections = new ConcurrentHashMap<>();

    /**
     * 定时任务执行器，用于心跳检测
     */
    private final ScheduledExecutorService heartbeatExecutor = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread thread = new Thread(r, "sse-heartbeat");
        thread.setDaemon(true);
        return thread;
    });

    /**
     * 心跳间隔（秒）
     */
    private static final int HEARTBEAT_INTERVAL = 30;

    /**
     * 连接超时时间（毫秒）
     */
    private static final long TIMEOUT = 60 * 60 * 1000L; // 1小时

    /**
     * 最大连接数上限
     */
    private static final int MAX_CONNECTIONS = 5000;

    public SseConnectionManager() {
        // 启动心跳检测任务
        startHeartbeat();
    }

    /**
     * 创建 SSE 连接
     * 
     * @param userId 用户ID
     * @return SseEmitter
     */
    public SseEmitter createConnection(String userId) {
        // 检查连接数上限
        if (connections.size() >= MAX_CONNECTIONS) {
            log.warn("SSE连接数已达上限({})，拒绝新连接: userId={}", MAX_CONNECTIONS, userId);
            throw new IllegalStateException("SSE连接数已达上限，请稍后重试");
        }

        // 关闭旧连接
        closeConnection(userId);

        // 创建新连接
        SseEmitter emitter = new SseEmitter(TIMEOUT);
        connections.put(userId, emitter);

        // 设置回调
        emitter.onCompletion(() -> {
            log.info("SSE连接完成: userId={}", userId);
            connections.remove(userId);
        });

        emitter.onTimeout(() -> {
            log.warn("SSE连接超时: userId={}", userId);
            connections.remove(userId);
        });

        emitter.onError((ex) -> {
            log.error("SSE连接错误: userId={}", userId, ex);
            connections.remove(userId);
        });

        // 发送初始连接消息
        try {
            emitter.send(SseEmitter.event()
                    .name("connected")
                    .data("{\"message\":\"连接成功\",\"timestamp\":" + System.currentTimeMillis() + "}"));
        } catch (IOException e) {
            log.error("发送初始消息失败: userId={}", userId, e);
        }

        log.info("SSE连接创建成功: userId={}, 当前连接数={}", userId, connections.size());
        return emitter;
    }

    /**
     * 关闭指定用户的 SSE 连接
     * 
     * @param userId 用户ID
     */
    public void closeConnection(String userId) {
        SseEmitter emitter = connections.remove(userId);
        if (emitter != null) {
            emitter.complete();
            log.info("SSE连接已关闭: userId={}", userId);
        }
    }

    /**
     * 向指定用户发送消息
     * 
     * @param userId 用户ID
     * @param eventName 事件名称
     * @param data 数据
     * @return 是否发送成功
     */
    public boolean sendMessage(String userId, String eventName, Object data) {
        SseEmitter emitter = connections.get(userId);
        if (emitter == null) {
            log.warn("用户未连接SSE: userId={}", userId);
            return false;
        }

        try {
            emitter.send(SseEmitter.event()
                    .name(eventName)
                    .data(data));
            return true;
        } catch (IOException e) {
            log.error("发送SSE消息失败: userId={}, event={}", userId, eventName, e);
            connections.remove(userId);
            return false;
        }
    }

    /**
     * 向指定用户发送通知消息
     * 
     * @param userId 用户ID
     * @param title 标题
     * @param content 内容
     * @param type 类型（info/warning/error/success）
     * @return 是否发送成功
     */
    public boolean sendNotification(String userId, String title, String content, String type) {
        String message = String.format(
                "{\"title\":\"%s\",\"content\":\"%s\",\"type\":\"%s\",\"timestamp\":%d}",
                title, content, type, System.currentTimeMillis()
        );
        return sendMessage(userId, "notification", message);
    }

    /**
     * 发送批量操作进度
     * 
     * @param userId 用户ID
     * @param taskId 任务ID
     * @param current 当前进度
     * @param total 总数
     * @return 是否发送成功
     */
    public boolean sendProgress(String userId, String taskId, int current, int total) {
        String progress = String.format(
                "{\"taskId\":\"%s\",\"current\":%d,\"total\":%d,\"percent\":%.2f,\"timestamp\":%d}",
                taskId, current, total, (double) current / total * 100, System.currentTimeMillis()
        );
        return sendMessage(userId, "progress", progress);
    }

    /**
     * 发送任务完成消息
     * 
     * @param userId 用户ID
     * @param taskId 任务ID
     * @param successCount 成功数量
     * @param failCount 失败数量
     * @return 是否发送成功
     */
    public boolean sendTaskComplete(String userId, String taskId, int successCount, int failCount) {
        String result = String.format(
                "{\"taskId\":\"%s\",\"successCount\":%d,\"failCount\":%d,\"status\":\"completed\",\"timestamp\":%d}",
                taskId, successCount, failCount, System.currentTimeMillis()
        );
        return sendMessage(userId, "taskComplete", result);
    }

    /**
     * 获取当前活跃连接数
     * 
     * @return 连接数
     */
    public int getConnectionCount() {
        return connections.size();
    }

    /**
     * 检查用户是否已连接
     * 
     * @param userId 用户ID
     * @return 是否已连接
     */
    public boolean isConnected(String userId) {
        return connections.containsKey(userId);
    }

    /**
     * 关闭所有连接
     */
    public void closeAllConnections() {
        connections.forEach((userId, emitter) -> {
            try {
                emitter.complete();
                log.info("关闭SSE连接: userId={}", userId);
            } catch (Exception e) {
                log.error("关闭SSE连接失败: userId={}", userId, e);
            }
        });
        connections.clear();
        log.info("所有SSE连接已关闭");
    }

    /**
     * 启动心跳检测
     */
    private void startHeartbeat() {
        heartbeatExecutor.scheduleAtFixedRate(() -> {
            try {
                connections.forEach((userId, emitter) -> {
                    try {
                        emitter.send(SseEmitter.event()
                                .name("heartbeat")
                                .data("{\"timestamp\":" + System.currentTimeMillis() + "}"));
                    } catch (IOException e) {
                        log.warn("心跳发送失败，移除连接: userId={}", userId, e);
                        connections.remove(userId);
                    }
                });
            } catch (Exception e) {
                log.error("心跳检测异常", e);
            }
        }, HEARTBEAT_INTERVAL, HEARTBEAT_INTERVAL, TimeUnit.SECONDS);

        log.info("SSE心跳检测已启动，间隔: {}秒", HEARTBEAT_INTERVAL);
    }

    /**
     * 销毁时清理资源（Spring 容器关闭时自动调用）
     */
    @PreDestroy
    public void destroy() {
        closeAllConnections();
        heartbeatExecutor.shutdown();
        try {
            if (!heartbeatExecutor.awaitTermination(5, TimeUnit.SECONDS)) {
                heartbeatExecutor.shutdownNow();
            }
        } catch (InterruptedException e) {
            heartbeatExecutor.shutdownNow();
            Thread.currentThread().interrupt();
        }
        log.info("SSE连接管理器已销毁");
    }
}
