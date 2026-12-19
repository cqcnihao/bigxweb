package com.cqcnihao.bigx.flowjet.server.messaging;

import com.cqcnihao.bigx.flowjet.core.messaging.JetFlowMsgSendService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;

/** 每 30s 扫描本地消息表重投；超过次数进死信（status=3）。 */
@Slf4j
public class JetFlowRetryTask {

    private final JetFlowMsgSendService messenger;
    private final int batchSize;

    public JetFlowRetryTask(JetFlowMsgSendService messenger, int batchSize) {
        this.messenger = messenger;
        this.batchSize = batchSize;
    }

    @Scheduled(fixedDelayString = "${flowable-jet.retry-interval:30}", timeUnit = java.util.concurrent.TimeUnit.SECONDS)
    public void retry() {
        int ok = messenger.retryPending(batchSize);
        if (ok > 0) {
            log.debug("[flow-jet] 本次重投成功 {} 条", ok);
        }
    }
}
