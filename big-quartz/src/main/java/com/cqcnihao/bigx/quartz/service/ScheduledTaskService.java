package com.cqcnihao.bigx.quartz.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.repository.IRepository;
import com.cqcnihao.bigx.quartz.dto.ExecutionLogVO;
import com.cqcnihao.bigx.quartz.dto.TaskDTO;
import com.cqcnihao.bigx.quartz.dto.TaskVO;
import com.cqcnihao.bigx.quartz.entity.ScheduledExecutionLog;
import com.cqcnihao.bigx.quartz.entity.ScheduledTask;

import java.util.List;

public interface ScheduledTaskService extends IRepository<ScheduledTask> {

    IPage<TaskVO> page(long current, long size, String jobName, Integer status);

    TaskVO get(Long id);

    TaskVO create(TaskDTO dto);

    TaskVO update(TaskDTO dto);

    void delete(Long id);

    void pause(Long id);

    void resume(Long id);

    void trigger(Long id);

    void recordExecution(ScheduledExecutionLog log);

    IPage<ExecutionLogVO> logPage(long current, long size, Long taskId, Integer status, String jobName, String triggerType);

    void deleteLogs(List<Long> ids);
}