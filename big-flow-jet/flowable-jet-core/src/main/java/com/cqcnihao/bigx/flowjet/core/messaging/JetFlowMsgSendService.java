package com.cqcnihao.bigx.flowjet.core.messaging;

import com.cqcnihao.bigx.flowjet.common.event.ProcessStatusChangedEvent;
import com.cqcnihao.bigx.flowjet.common.spi.FlowMessageSender;
import com.cqcnihao.bigx.flowjet.core.db.JetBizDao;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;

import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/** 本地消息表 + 提交后投递 + 失败退避重投 + 死信。 */
public class JetFlowMsgSendService {

    private static final int RETRY_BASE_SECONDS = 30;
    private static final int RETRY_MAX_SECONDS = 3600;

    private final JetBizDao dao;
    private final FlowMessageSender sender;
    private final ObjectMapper mapper;
    private final String topic;
    private final int maxRetry;

    public JetFlowMsgSendService(JetBizDao dao, FlowMessageSender sender, ObjectMapper mapper,
                                 String topic, int maxRetry) {
        this.dao = dao;
        this.sender = sender;
        this.mapper = mapper;
        this.topic = topic == null || topic.isBlank() ? "flow_jet_msg" : topic;
        this.maxRetry = Math.max(1, maxRetry);
    }

    /** 与业务动作同事务调用；事务提交后才真正投递。 */
    public void publish(ProcessStatusChangedEvent event) {
        try {
            dao.insertMessage(event.msgId(), event.processInstanceId(), event.bizType(), event.bizId(),
                    event.processStatus(), mapper.writeValueAsString(event), topic);
        } catch (Exception e) {
            throw new IllegalStateException("审批事件落库失败，业务动作应回滚", e);
        }
        afterCommit(() -> send(event));
    }

    private void afterCommit(Runnable action) {
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    action.run();
                }
            });
        } else {
            action.run();
        }
    }

    /** 返回本次成功投递条数。 */
    public int send(ProcessStatusChangedEvent event) {
        Map<String, Object> row = dao.getMessage(event.msgId());
        int attempts = row == null || row.get("retry_count") == null
                ? 0 : ((Number) row.get("retry_count")).intValue() + 1;
        try {
            sender.send(event);
            dao.markMessage(1, attempts, null, event.msgId());
            return 1;
        } catch (Exception e) {
            int status = attempts >= maxRetry ? 3 : 2;
            dao.markMessage(status, attempts, e.toString(), retryDelaySeconds(attempts), event.msgId());
            return 0;
        }
    }

    /** 定时扫描：status IN (0,2) 且 retry_count < maxRetry。 */
    public int retryPending(int batchSize) {
        int ok = 0;
        for (Map<String, Object> row : dao.retryCandidates(maxRetry, batchSize)) {
            String json = String.valueOf(row.get("event_data"));
            try {
                ProcessStatusChangedEvent event = mapper.readValue(json, ProcessStatusChangedEvent.class);
                ok += send(event);
            } catch (Exception e) {
                Object retryCount = row.get("retry_count");
                int attempts = retryCount == null ? 1 : ((Number) retryCount).intValue() + 1;
                int status = attempts >= maxRetry ? 3 : 2;
                dao.markMessage(status, attempts, e.toString(), retryDelaySeconds(attempts),
                        String.valueOf(row.get("msg_id")));
            }
        }
        return ok;
    }

    /** 30s、60s、120s ... 最多 1h，与扫描周期错开，避免下游故障时固定频率风暴式重投。 */
    private static int retryDelaySeconds(int attempts) {
        int shift = Math.min(Math.max(attempts - 1, 0), 7);
        return (int) Math.min(RETRY_MAX_SECONDS, (long) RETRY_BASE_SECONDS << shift);
    }

    public int compensate(String msgId) {
        return dao.resetMessage(msgId);
    }
}
