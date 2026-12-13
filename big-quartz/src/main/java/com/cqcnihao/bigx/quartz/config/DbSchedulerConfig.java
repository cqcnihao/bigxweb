package com.cqcnihao.bigx.quartz.config;

import com.github.kagkarlsson.scheduler.SchedulerName;
import com.github.kagkarlsson.scheduler.boot.config.DbSchedulerOverrides;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class DbSchedulerConfig {

    /**
     * MySQL 8+/MariaDB 使用无时区的 TIMESTAMP 类型，必须开启 UTC 持久化，
     * 否则跨时区部署时执行时间会偏移。starter 属性未暴露该开关，用 overrides 注入。
     */
    @Bean
    public DbSchedulerOverrides dbSchedulerOverrides() {
        return DbSchedulerOverrides.builder()
                .schedulerName(new SchedulerName.Fixed("bigx-db-scheduler"))
                .customizeBuilder(builder -> builder.alwaysPersistTimestampInUTC())
                .build();
    }
}
