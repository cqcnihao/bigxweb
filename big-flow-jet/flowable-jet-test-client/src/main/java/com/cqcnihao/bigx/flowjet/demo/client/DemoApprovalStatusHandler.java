package com.cqcnihao.bigx.flowjet.demo.client;

import com.cqcnihao.bigx.flowjet.client.ApprovalStatusEvent;
import com.cqcnihao.bigx.flowjet.client.JetApprovalStatusHandler;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/** HTTP 模式（event-type=default）下唯一需要实现的接口。 */
@Slf4j
@Component
public class DemoApprovalStatusHandler implements JetApprovalStatusHandler {

    @Override
    public void onApprovalStatusChanged(ApprovalStatusEvent event) {
        log.info("[demo-client] 收到审批事件 eventId={} type={} piid={} action={} status={} operator={}",
                event.eventId(), event.eventType(), event.processInstanceId(),
                event.action(), event.status(), event.operatorName());
    }
}
