package com.cqcnihao.bigx.quartz.task;

import com.cqcnihao.bigx.quartz.demo.DemoTaskBean;
import com.github.kagkarlsson.scheduler.task.helper.RecurringTask;
import com.github.kagkarlsson.scheduler.task.helper.Tasks;
import com.github.kagkarlsson.scheduler.task.schedule.FixedDelay;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.LocalDateTime;

@Slf4j
@Configuration
public class DbSchedulerDemoTask {

    /**
     * db-scheduler 示例：每 30 秒执行一次。与 Quartz 的任务完全独立，
     * 由 starter 自动收集 Task Bean 并在启动时调度。
     */
    @Bean
    public RecurringTask<Void> dbSchedulerDemoRecurringTask(DemoTaskBean demoTaskBean) {
        return Tasks.recurring("db-scheduler-demo-heartbeat", FixedDelay.ofSeconds(30))
                .execute((instance, context) -> {
                    log.info("[db-scheduler] demo heartbeat at {}", LocalDateTime.now());
                    demoTaskBean.helloWorld();
                });
    }
}
