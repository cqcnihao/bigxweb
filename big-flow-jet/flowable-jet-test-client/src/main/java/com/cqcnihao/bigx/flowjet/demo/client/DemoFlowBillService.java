package com.cqcnihao.bigx.flowjet.demo.client;

import com.cqcnihao.bigx.flowjet.core.spi.FlowBillService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/** Kafka 模式（event-type=kafka）下的业务单据回调；按 bizType 匹配。 */
@Slf4j
@Component
public class DemoFlowBillService implements FlowBillService {

    @Override
    public String bizType() {
        return "demo-leave";
    }

    @Override
    public void onProcessApproved(String bizId, String bizType, String comment) {
        log.info("[demo-client] 单据 {} 审批通过: {}", bizId, comment);
    }

    @Override
    public void onProcessRejected(String bizId, String bizType, String comment) {
        log.info("[demo-client] 单据 {} 审批驳回: {}", bizId, comment);
    }

    @Override
    public void onProcessCancelled(String bizId, String bizType, String comment) {
        log.info("[demo-client] 单据 {} 已撤回: {}", bizId, comment);
    }

    @Override
    public void onProcessReturned(String bizId, String bizType, String comment) {
        log.info("[demo-client] 单据 {} 被打回: {}", bizId, comment);
    }
}
