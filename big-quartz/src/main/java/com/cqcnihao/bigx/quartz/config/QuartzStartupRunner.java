package com.cqcnihao.bigx.quartz.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import com.cqcnihao.bigx.quartz.entity.ScheduledTask;
import com.cqcnihao.bigx.quartz.mapper.ScheduledTaskMapper;
import com.cqcnihao.bigx.quartz.service.impl.ScheduledTaskServiceImpl;

import java.util.List;

@Slf4j
@Component
public class QuartzStartupRunner implements ApplicationRunner {

    private final ScheduledTaskMapper taskMapper;
    private final ScheduledTaskServiceImpl taskService;

    public QuartzStartupRunner(ScheduledTaskMapper taskMapper, ScheduledTaskServiceImpl taskService) {
        this.taskMapper = taskMapper;
        this.taskService = taskService;
    }

    @Override
    public void run(ApplicationArguments args) {
        List<ScheduledTask> tasks = taskMapper.selectList(null);
        log.info("启动装载定时任务，共 {} 条", tasks.size());
        taskService.scheduleAllStartupTasks(tasks);
    }
}