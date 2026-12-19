package com.cqcnihao.bigx.flowjet.common.event;

/** 服务端 → 业务系统的审批状态变更消息（msgId 为全局幂等键）。 */
public record ProcessStatusChangedEvent(
        String msgId,
        String processInstanceId,
        String bizType,
        String businessKey,
        String bizId,
        int processStatus,
        String eventType,
        long timestamp,
        String comment,
        String taskId,
        String taskName,
        String assignee,
        String processDefinitionKey) {
}
