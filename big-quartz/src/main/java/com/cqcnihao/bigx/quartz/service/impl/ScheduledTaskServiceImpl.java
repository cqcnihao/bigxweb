package com.cqcnihao.bigx.quartz.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.repository.AbstractRepository;
import com.cqcnihao.bigx.core.exception.BusinessException;
import com.cqcnihao.bigx.quartz.dto.ExecutionLogVO;
import com.cqcnihao.bigx.quartz.dto.TaskDTO;
import com.cqcnihao.bigx.quartz.dto.TaskVO;
import com.cqcnihao.bigx.quartz.entity.ScheduledExecutionLog;
import com.cqcnihao.bigx.quartz.entity.ScheduledTask;
import com.cqcnihao.bigx.quartz.mapper.ScheduledExecutionLogMapper;
import com.cqcnihao.bigx.quartz.mapper.ScheduledTaskMapper;
import com.cqcnihao.bigx.quartz.service.ScheduledTaskService;
import lombok.extern.slf4j.Slf4j;
import org.quartz.CronScheduleBuilder;
import org.quartz.Job;
import org.quartz.JobBuilder;
import org.quartz.JobDataMap;
import org.quartz.JobDetail;
import org.quartz.JobKey;
import org.quartz.Scheduler;
import org.quartz.SchedulerException;
import org.quartz.Trigger;
import org.quartz.TriggerBuilder;
import org.quartz.TriggerKey;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Date;
import java.util.List;
import java.util.TimeZone;

@Slf4j
@Service
public class ScheduledTaskServiceImpl
        extends AbstractRepository<ScheduledTaskMapper, ScheduledTask>
        implements ScheduledTaskService {

    private final ScheduledTaskMapper baseMapper;
    private final ScheduledExecutionLogMapper logMapper;
    private final Scheduler scheduler;

    public ScheduledTaskServiceImpl(ScheduledTaskMapper baseMapper,
                                    ScheduledExecutionLogMapper logMapper,
                                    Scheduler scheduler) {
        this.baseMapper = baseMapper;
        this.logMapper = logMapper;
        this.scheduler = scheduler;
    }

    @Override
    public ScheduledTaskMapper getBaseMapper() {
        return baseMapper;
    }

    @Override
    public boolean saveBatch(java.util.Collection<ScheduledTask> entityList, int batchSize) {
        entityList.forEach(this::save);
        return true;
    }

    @Override
    public boolean saveOrUpdateBatch(java.util.Collection<ScheduledTask> entityList, int batchSize) {
        entityList.forEach(this::saveOrUpdate);
        return true;
    }

    @Override
    public boolean updateBatchById(java.util.Collection<ScheduledTask> entityList, int batchSize) {
        entityList.forEach(this::updateById);
        return true;
    }

    @Override
    public IPage<TaskVO> page(long current, long size, String jobName, Integer status) {
        LambdaQueryWrapper<ScheduledTask> wrapper = new LambdaQueryWrapper<ScheduledTask>()
                .like(StringUtils.hasText(jobName), ScheduledTask::getJobName, jobName)
                .eq(status != null, ScheduledTask::getStatus, status)
                .orderByDesc(ScheduledTask::getId);
        Page<ScheduledTask> page = new Page<>(current, size);
        Page<ScheduledTask> result = (Page<ScheduledTask>) this.page(page, wrapper);
        List<TaskVO> vos = result.getRecords().stream().map(this::toVO).toList();
        Page<TaskVO> voPage = new Page<>(result.getCurrent(), result.getSize(), result.getTotal());
        voPage.setRecords(vos);
        return voPage;
    }

    @Override
    public TaskVO get(Long id) {
        ScheduledTask task = this.getById(id);
        if (task == null) {
            throw new BusinessException("404", "任务不存在");
        }
        return toVO(task);
    }

    @Override
    @Transactional
    public TaskVO create(TaskDTO dto) {
        checkNameGroupUnique(dto.getJobName(), dto.getJobGroup(), null);
        ScheduledTask task = new ScheduledTask();
        applyDto(task, dto);
        task.setStatus(dto.getStatus() == null ? 1 : dto.getStatus());
        task.setCreateBy(StpUtil.isLogin() ? StpUtil.getLoginIdAsLong() : null);
        task.setCreateTime(LocalDateTime.now());
        task.setUpdateTime(LocalDateTime.now());
        this.save(task);
        if (task.getStatus() == 1) {
            scheduleInternal(task);
        }
        return toVO(task);
    }

    @Override
    @Transactional
    public TaskVO update(TaskDTO dto) {
        if (dto.getId() == null) {
            throw new BusinessException("400", "ID 不能为空");
        }
        ScheduledTask exist = this.getById(dto.getId());
        if (exist == null) {
            throw new BusinessException("404", "任务不存在");
        }
        checkNameGroupUnique(dto.getJobName(), dto.getJobGroup(), dto.getId());

        unscheduleInternal(exist);

        applyDto(exist, dto);
        exist.setUpdateTime(LocalDateTime.now());
        this.updateById(exist);

        if (exist.getStatus() != null && exist.getStatus() == 1) {
            scheduleInternal(exist);
        }
        return toVO(exist);
    }

    @Override
    @Transactional
    public void delete(Long id) {
        ScheduledTask task = this.getById(id);
        if (task == null) {
            throw new BusinessException("404", "任务不存在");
        }
        unscheduleInternal(task);
        this.removeById(id);
        LambdaQueryWrapper<ScheduledExecutionLog> wrapper = new LambdaQueryWrapper<ScheduledExecutionLog>()
                .eq(ScheduledExecutionLog::getTaskId, id);
        logMapper.delete(wrapper);
    }

    @Override
    @Transactional
    public void pause(Long id) {
        ScheduledTask task = this.getById(id);
        if (task == null) {
            throw new BusinessException("404", "任务不存在");
        }
        unscheduleInternal(task);
        ScheduledTask update = new ScheduledTask();
        update.setId(id);
        update.setStatus(0);
        update.setUpdateTime(LocalDateTime.now());
        this.updateById(update);
    }

    @Override
    @Transactional
    public void resume(Long id) {
        ScheduledTask task = this.getById(id);
        if (task == null) {
            throw new BusinessException("404", "任务不存在");
        }
        ScheduledTask update = new ScheduledTask();
        update.setId(id);
        update.setStatus(1);
        update.setUpdateTime(LocalDateTime.now());
        this.updateById(update);
        ScheduledTask fresh = this.getById(id);
        scheduleInternal(fresh);
    }

    @Override
    public void trigger(Long id) {
        ScheduledTask task = this.getById(id);
        if (task == null) {
            throw new BusinessException("404", "任务不存在");
        }
        try {
            if (!scheduler.checkExists(jobKey(task))) {
                scheduleInternal(task);
            }
            scheduler.triggerJob(jobKey(task), buildDataMap(task));
        } catch (SchedulerException e) {
            throw new BusinessException("500", "手动触发失败: " + e.getMessage());
        }
        log.info("手动触发定时任务 {}#{}", task.getJobGroup(), task.getJobName());
    }

    @Override
    public void recordExecution(ScheduledExecutionLog execLog) {
        logMapper.insert(execLog);
        if (execLog.getStatus() != null) {
            updateTaskRuntimeFields(execLog);
        }
    }

    @Override
    public IPage<ExecutionLogVO> logPage(long current, long size, Long taskId, Integer status, String jobName, String triggerType) {
        LambdaQueryWrapper<ScheduledExecutionLog> wrapper = new LambdaQueryWrapper<ScheduledExecutionLog>()
                .eq(taskId != null, ScheduledExecutionLog::getTaskId, taskId)
                .eq(status != null, ScheduledExecutionLog::getStatus, status)
                .like(StringUtils.hasText(jobName), ScheduledExecutionLog::getJobName, jobName)
                .eq(StringUtils.hasText(triggerType), ScheduledExecutionLog::getTriggerType, triggerType)
                .orderByDesc(ScheduledExecutionLog::getStartTime)
                .orderByDesc(ScheduledExecutionLog::getId);
        Page<ScheduledExecutionLog> page = logMapper.selectPage(new Page<>(current, size), wrapper);
        List<ExecutionLogVO> vos = page.getRecords().stream().map(this::toLogVO).toList();
        Page<ExecutionLogVO> result = new Page<>(page.getCurrent(), page.getSize(), page.getTotal());
        result.setRecords(vos);
        return result;
    }

    @Override
    public void deleteLogs(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return;
        }
        logMapper.deleteBatchIds(ids);
    }

    public void scheduleAllStartupTasks(List<ScheduledTask> tasks) {
        for (ScheduledTask task : tasks) {
            if (task.getStatus() == 1) {
                try {
                    if (!scheduler.checkExists(jobKey(task))) {
                        scheduleInternal(task);
                    }
                } catch (SchedulerException e) {
                    log.warn("启动装载任务失败 {}#{}: {}", task.getJobGroup(), task.getJobName(), e.getMessage());
                }
            }
        }
    }

    private void scheduleInternal(ScheduledTask task) {
        try {
            JobDataMap dataMap = buildDataMap(task);
            Class<? extends Job> jobClass = task.getConcurrent() != null && task.getConcurrent() == 1
                    ? com.cqcnihao.bigx.quartz.job.SpringReflectJob.class
                    : com.cqcnihao.bigx.quartz.job.SpringReflectJobDisallowConcurrent.class;

            JobDetail jobDetail = JobBuilder.newJob(jobClass)
                    .withIdentity(jobKey(task))
                    .withDescription(task.getRemark())
                    .usingJobData(dataMap)
                    .storeDurably()
                    .requestRecovery()
                    .build();

            CronScheduleBuilder cronBuilder = CronScheduleBuilder
                    .cronSchedule(task.getCronExpression())
                    .inTimeZone(TimeZone.getTimeZone(ZoneId.systemDefault()));

            String misfire = task.getMisfirePolicy();
            if ("立即执行一次".equals(misfire) || !StringUtils.hasText(misfire)) {
                cronBuilder.withMisfireHandlingInstructionFireAndProceed();
            } else if ("放弃执行".equals(misfire)) {
                cronBuilder.withMisfireHandlingInstructionDoNothing();
            } else if ("忽略并继续".equals(misfire)) {
                cronBuilder.withMisfireHandlingInstructionIgnoreMisfires();
            }

            JobKey jobKey = jobKey(task);
            Trigger trigger = TriggerBuilder.newTrigger()
                    .withIdentity(triggerKey(task))
                    .forJob(jobKey)
                    .withSchedule(cronBuilder)
                    .build();

            // Job 已存在时（如暂停后恢复），只替换触发器，避免重复注册报
            // "Unable to store Job ... because one already exists"
            if (scheduler.checkExists(jobKey)) {
                scheduler.rescheduleJob(triggerKey(task), trigger);
            } else {
                scheduler.addJob(jobDetail, true);
                scheduler.scheduleJob(trigger);
            }

            Date nextFireTime = trigger.getNextFireTime();
            if (nextFireTime != null) {
                task.setNextRunTime(nextFireTime.toInstant()
                        .atZone(ZoneId.systemDefault()).toLocalDateTime());
                baseMapper.updateById(task);
            }
        } catch (SchedulerException e) {
            throw new BusinessException("500", "注册 Quartz Job 失败: " + e.getMessage());
        }
    }

    private void unscheduleInternal(ScheduledTask task) {
        try {
            if (scheduler.checkExists(jobKey(task))) {
                scheduler.deleteJob(jobKey(task));
            }
        } catch (SchedulerException e) {
            log.warn("移除 Quartz Job 失败 {}#{}: {}", task.getJobGroup(), task.getJobName(), e.getMessage());
        }
    }

    private JobKey jobKey(ScheduledTask task) {
        String group = StringUtils.hasText(task.getJobGroup()) ? task.getJobGroup() : "DEFAULT";
        return JobKey.jobKey(task.getJobName(), group);
    }

    private TriggerKey triggerKey(ScheduledTask task) {
        String group = StringUtils.hasText(task.getJobGroup()) ? task.getJobGroup() : "DEFAULT";
        return TriggerKey.triggerKey(task.getJobName() + "_trigger", group);
    }

    private JobDataMap buildDataMap(ScheduledTask task) {
        JobDataMap map = new JobDataMap();
        map.put("taskId", task.getId());
        map.put("jobName", task.getJobName());
        map.put("jobGroup", StringUtils.hasText(task.getJobGroup()) ? task.getJobGroup() : "DEFAULT");
        map.put("invokeTarget", task.getInvokeTarget());
        map.put("cronExpression", task.getCronExpression());
        return map;
    }

    private void updateTaskRuntimeFields(ScheduledExecutionLog execLog) {
        ScheduledTask update = new ScheduledTask();
        update.setId(execLog.getTaskId());
        if (execLog.getStartTime() != null) {
            update.setLastRunTime(execLog.getStartTime());
        }
        try {
            TriggerKey tk = TriggerKey.triggerKey(
                    execLog.getJobName() + "_trigger",
                    StringUtils.hasText(execLog.getJobGroup()) ? execLog.getJobGroup() : "DEFAULT");
            Trigger trigger = scheduler.getTrigger(tk);
            if (trigger != null && trigger.getNextFireTime() != null) {
                update.setNextRunTime(trigger.getNextFireTime().toInstant()
                        .atZone(ZoneId.systemDefault()).toLocalDateTime());
            }
        } catch (SchedulerException e) {
            log.warn("读取下次执行时间失败: {}", e.getMessage());
        }
        baseMapper.updateById(update);
    }

    private void checkNameGroupUnique(String jobName, String jobGroup, Long excludeId) {
        if (!StringUtils.hasText(jobName)) {
            throw new BusinessException("400", "任务名称不能为空");
        }
        String group = StringUtils.hasText(jobGroup) ? jobGroup : "DEFAULT";
        LambdaQueryWrapper<ScheduledTask> wrapper = new LambdaQueryWrapper<ScheduledTask>()
                .eq(ScheduledTask::getJobName, jobName)
                .eq(ScheduledTask::getJobGroup, group);
        if (excludeId != null) {
            wrapper.ne(ScheduledTask::getId, excludeId);
        }
        Long count = this.count(wrapper);
        if (count != null && count > 0) {
            throw new BusinessException("400", "同分组下任务名称已存在");
        }
    }

    private void applyDto(ScheduledTask task, TaskDTO dto) {
        task.setJobName(dto.getJobName());
        task.setJobGroup(StringUtils.hasText(dto.getJobGroup()) ? dto.getJobGroup() : "DEFAULT");
        task.setInvokeTarget(dto.getInvokeTarget());
        task.setCronExpression(dto.getCronExpression());
        task.setMisfirePolicy(StringUtils.hasText(dto.getMisfirePolicy()) ? dto.getMisfirePolicy() : "立即执行一次");
        task.setConcurrent(dto.getConcurrent() == null ? 0 : dto.getConcurrent());
        if (dto.getStatus() != null) {
            task.setStatus(dto.getStatus());
        }
        task.setRemark(dto.getRemark());
    }

    private TaskVO toVO(ScheduledTask task) {
        TaskVO vo = new TaskVO();
        vo.setId(task.getId());
        vo.setJobName(task.getJobName());
        vo.setJobGroup(task.getJobGroup());
        vo.setInvokeTarget(task.getInvokeTarget());
        vo.setCronExpression(task.getCronExpression());
        vo.setMisfirePolicy(task.getMisfirePolicy());
        vo.setConcurrent(task.getConcurrent());
        vo.setStatus(task.getStatus());
        vo.setRemark(task.getRemark());
        vo.setLastRunTime(task.getLastRunTime());
        vo.setNextRunTime(task.getNextRunTime());
        vo.setCreateBy(task.getCreateBy());
        vo.setCreateTime(task.getCreateTime());
        vo.setUpdateTime(task.getUpdateTime());
        return vo;
    }

    private ExecutionLogVO toLogVO(ScheduledExecutionLog log) {
        ExecutionLogVO vo = new ExecutionLogVO();
        vo.setId(log.getId());
        vo.setTaskId(log.getTaskId());
        vo.setJobName(log.getJobName());
        vo.setJobGroup(log.getJobGroup());
        vo.setInvokeTarget(log.getInvokeTarget());
        vo.setCronExpression(log.getCronExpression());
        vo.setTriggerType(log.getTriggerType());
        vo.setStartTime(log.getStartTime());
        vo.setEndTime(log.getEndTime());
        vo.setDurationMs(log.getDurationMs());
        vo.setStatus(log.getStatus());
        vo.setErrorMessage(log.getErrorMessage());
        vo.setCreateTime(log.getCreateTime());
        return vo;
    }
}