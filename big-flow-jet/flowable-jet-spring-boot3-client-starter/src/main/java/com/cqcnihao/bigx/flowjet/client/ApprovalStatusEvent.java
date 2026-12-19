package com.cqcnihao.bigx.flowjet.client;

import java.util.Map;

/** 与服务端事件 JSON 结构一致（两 starter 不互相依赖）。 */
public record ApprovalStatusEvent(
        String eventId, String eventType, String processInstanceId, String processDefinitionKey,
        String businessKey, String taskId, String taskName, String assignee, String action,
        String status, String operatorId, String operatorName, Map<String, Object> variables, long occurredAt,
        String bizType) {

    public static final String TYPE_TASK_CREATED = "TASK_CREATED";
    public static final String TYPE_TASK_COMPLETED = "TASK_COMPLETED";
    public static final String TYPE_PROCESS_FINISHED = "PROCESS_FINISHED";
    public static final String TYPE_PROCESS_CANCELLED = "PROCESS_CANCELLED";
}
