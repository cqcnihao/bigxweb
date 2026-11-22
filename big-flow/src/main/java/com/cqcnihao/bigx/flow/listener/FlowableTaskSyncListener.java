package com.cqcnihao.bigx.flow.listener;

import com.cqcnihao.bigx.flow.service.FlowWebhookService;
import lombok.extern.slf4j.Slf4j;
import org.flowable.common.engine.api.delegate.event.FlowableEvent;
import org.flowable.common.engine.api.delegate.event.FlowableEventListener;
import org.flowable.engine.delegate.event.FlowableActivityEvent;
import org.flowable.engine.delegate.event.FlowableProcessEngineEvent;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

/**
 * Flowable 全局事件监听器
 * <p>
 * 职责：
 * 1. 记录流程引擎关键事件日志，辅助问题排查
 * 2. 在关键事件发生时自动触发匹配的 Webhook
 * <p>
 * 任务状态同步由 FlowTaskServiceImpl 手动同步机制负责，
 * 避免与引擎事件监听器产生重复更新冲突。
 *
 * @author bigweb
 */
@Slf4j
@Component
public class FlowableTaskSyncListener implements FlowableEventListener {

    @Autowired
    private FlowWebhookService webhookService;

    @Override
    public void onEvent(FlowableEvent event) {
        String typeName = event.getType().name();

        switch (typeName) {
            case "TASK_CREATED" -> {
                if (event instanceof FlowableActivityEvent activityEvent) {
                    log.debug("[引擎事件] 任务创建: processInstanceId={}, activityId={}",
                            activityEvent.getProcessInstanceId(), activityEvent.getActivityId());
                    triggerWebhookSafely("process.task_created", buildEventData(activityEvent));
                }
            }
            case "TASK_COMPLETED" -> {
                if (event instanceof FlowableActivityEvent activityEvent) {
                    log.debug("[引擎事件] 任务完成: processInstanceId={}, activityId={}",
                            activityEvent.getProcessInstanceId(), activityEvent.getActivityId());
                    triggerWebhookSafely("task.complete", buildEventData(activityEvent));
                }
            }
            case "PROCESS_STARTED" -> {
                if (event instanceof FlowableActivityEvent activityEvent) {
                    log.debug("[引擎事件] 流程启动: processInstanceId={}",
                            activityEvent.getProcessInstanceId());
                    triggerWebhookSafely("process.start", buildEventData(activityEvent));
                }
            }
            case "PROCESS_COMPLETED" -> {
                if (event instanceof FlowableActivityEvent activityEvent) {
                    log.debug("[引擎事件] 流程完成: processInstanceId={}",
                            activityEvent.getProcessInstanceId());
                    triggerWebhookSafely("process.complete", buildEventData(activityEvent));
                }
            }
            case "PROCESS_CANCELLED" -> {
                if (event instanceof FlowableActivityEvent activityEvent) {
                    log.debug("[引擎事件] 流程取消: processInstanceId={}",
                            activityEvent.getProcessInstanceId());
                    triggerWebhookSafely("process.cancel", buildEventData(activityEvent));
                }
            }
            default -> { /* 忽略其他事件 */ }
        }
    }

    /**
     * 安全触发 Webhook，异常不影响引擎执行
     */
    private void triggerWebhookSafely(String eventType, Map<String, Object> data) {
        try {
            webhookService.triggerWebhook(eventType, data);
        } catch (Exception e) {
            log.warn("Webhook自动触发失败: eventtype={}", eventType, e);
        }
    }

    /**
     * 构建 Webhook 事件数据
     */
    private Map<String, Object> buildEventData(FlowableActivityEvent activityEvent) {
        Map<String, Object> data = new HashMap<>();
        data.put("processInstanceId", activityEvent.getProcessInstanceId());
        data.put("processDefinitionId", activityEvent.getProcessDefinitionId());
        data.put("executionId", activityEvent.getExecutionId());
        if (activityEvent.getActivityId() != null) {
            data.put("activityId", activityEvent.getActivityId());
        }
        if (activityEvent.getActivityType() != null) {
            data.put("activityType", activityEvent.getActivityType());
        }
        data.put("timestamp", System.currentTimeMillis());
        return data;
    }

    @Override
    public boolean isFailOnException() {
        return false; // 监听器异常不影响流程执行
    }

    @Override
    public boolean isFireOnTransactionLifecycleEvent() {
        return false;
    }

    @Override
    public String getOnTransaction() {
        return null;
    }
}
