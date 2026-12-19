package com.cqcnihao.bigx.flowjet.core.messaging;

import com.cqcnihao.bigx.flowjet.common.event.ProcessStatusChangedEvent;
import com.cqcnihao.bigx.flowjet.common.event.ProcessStatusEnum;
import com.cqcnihao.bigx.flowjet.core.db.JetBizDao;
import com.cqcnihao.bigx.flowjet.core.spi.ApprovalStatusNotify;
import com.cqcnihao.bigx.flowjet.core.spi.FlowBillService;

import java.util.List;

/** 默认通知实现：按 msgId 幂等去重，再按 bizType 回调业务单据。 */
public class DefaultApprovalStatusNotify implements ApprovalStatusNotify {

    private final JetBizDao dao;
    private final List<FlowBillService> billServices;

    public DefaultApprovalStatusNotify(JetBizDao dao, List<FlowBillService> billServices) {
        this.dao = dao;
        this.billServices = billServices == null ? List.of() : billServices;
    }

    @Override
    public void notify(ProcessStatusChangedEvent event) {
        if (dao.eventReceived(event.msgId())) {
            return;
        }
        FlowBillService service = billServices.stream()
                .filter(s -> s.bizType().equals(event.bizType()))
                .findFirst().orElse(null);
        if (service == null) {
            throw new IllegalStateException("未注册 bizType=" + event.bizType() + " 的 FlowBillService");
        }
        String bizId = event.bizId();
        String type = event.bizType();
        String comment = event.comment();
        switch (ProcessStatusEnum.of(event.processStatus())) {
            case PASS -> service.onProcessApproved(bizId, type, comment);
            case BACK -> service.onProcessRejected(bizId, type, comment);
            case CANCEL -> service.onProcessCancelled(bizId, type, comment);
            case RETURN -> service.onProcessReturned(bizId, type, comment);
        }
        dao.markEventReceived(event);
    }
}
