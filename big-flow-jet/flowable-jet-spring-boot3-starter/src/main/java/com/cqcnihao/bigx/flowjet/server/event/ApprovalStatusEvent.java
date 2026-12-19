package com.cqcnihao.bigx.flowjet.server.event;

import com.cqcnihao.bigx.flowjet.common.event.ProcessStatusChangedEvent;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/** 审批状态变更事件；服务端与客户端 JSON 结构一致（两 starter 互不依赖）。 */
public record ApprovalStatusEvent(
        String eventId,
        String eventType,
        String processInstanceId,
        String processDefinitionKey,
        String businessKey,
        String taskId,
        String taskName,
        String assignee,
        String action,
        String status,
        String operatorId,
        String operatorName,
        Map<String, Object> variables,
        long occurredAt,
        String bizType) {

    public static final String TYPE_TASK_CREATED = "TASK_CREATED";
    public static final String TYPE_TASK_COMPLETED = "TASK_COMPLETED";
    public static final String TYPE_PROCESS_FINISHED = "PROCESS_FINISHED";
    public static final String TYPE_PROCESS_CANCELLED = "PROCESS_CANCELLED";

    public static ApprovalStatusEvent of(String type, String processInstanceId, String definitionKey,
                                         String businessKey, String taskId, String taskName, String assignee,
                                         String action, String status, Map<String, Object> variables,
                                         String operatorId, String operatorName, String bizType) {
        return new ApprovalStatusEvent(
                UUID.randomUUID().toString(),
                type, processInstanceId, definitionKey, businessKey, taskId, taskName, assignee,
                action, status, operatorId, operatorName,
                variables == null ? Map.of() : variables,
                Instant.now().toEpochMilli(), bizType);
    }

    /** core 事件转客户端统一事件体：default outbox 与 feign 直投共用同一映射，避免两种通道结构不一致。 */
    public static ApprovalStatusEvent fromProcessStatusChanged(ProcessStatusChangedEvent event,
                                                              String operatorId, String operatorName) {
        String type;
        String status;
        switch (event.processStatus()) {
            case 2 -> { type = TYPE_TASK_COMPLETED; status = "APPROVED"; }
            case 3 -> { type = TYPE_PROCESS_CANCELLED; status = "REJECTED"; }
            case 4 -> { type = TYPE_PROCESS_CANCELLED; status = "CANCELLED"; }
            case 5 -> { type = TYPE_TASK_CREATED; status = "PENDING"; }
            default -> { type = TYPE_TASK_COMPLETED; status = String.valueOf(event.processStatus()); }
        }
        return new ApprovalStatusEvent(
                event.msgId(), type, event.processInstanceId(),
                event.processDefinitionKey(), event.businessKey(), event.taskId(), event.taskName(), event.assignee(),
                event.eventType(), status, operatorId, operatorName,
                Map.of("bizId", event.bizId() == null ? "" : event.bizId(),
                        "comment", event.comment() == null ? "" : event.comment()),
                event.timestamp(), event.bizType());
    }
}
