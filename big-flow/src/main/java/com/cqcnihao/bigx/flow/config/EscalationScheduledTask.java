package com.cqcnihao.bigx.flow.config;

import com.cqcnihao.bigx.flow.service.FlowEscalationService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 自动升级定时任务
 * <p>
 * 每隔 5 分钟执行一次升级检查，自动处理超时任务。
 *
 * @author bigweb
 */
@Slf4j
@Component
public class EscalationScheduledTask {

    @Autowired
    private FlowEscalationService escalationService;

    /**
     * 每 5 分钟执行一次升级检查
     */
    @Scheduled(fixedRate = 5 * 60 * 1000, initialDelay = 60 * 1000)
    public void executeEscalationCheck() {
        log.debug("定时任务: 开始执行自动升级检查");
        try {
            escalationService.checkAndExecuteEscalation();
        } catch (Exception e) {
            log.error("定时任务: 自动升级检查异常", e);
        }
    }
}
