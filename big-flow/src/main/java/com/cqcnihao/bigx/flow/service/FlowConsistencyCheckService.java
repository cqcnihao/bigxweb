package com.cqcnihao.bigx.flow.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.cqcnihao.bigx.flow.entity.FlowInstance;
import com.cqcnihao.bigx.flow.entity.FlowTask;
import com.cqcnihao.bigx.flow.mapper.FlowInstanceMapper;
import com.cqcnihao.bigx.flow.mapper.FlowTaskMapper;
import lombok.extern.slf4j.Slf4j;
import org.flowable.engine.RuntimeService;
import org.flowable.engine.TaskService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Flowable 与本地表数据一致性巡检服务
 * <p>
 * 定时检查本地数据是否与 Flowable 引擎状态一致，
 * 发现不一致时记录告警日志，供人工介入修复。
 *
 * @author bigweb
 */
@Slf4j
@Service
public class FlowConsistencyCheckService {

    @Autowired
    private FlowInstanceMapper flowInstanceMapper;

    @Autowired
    private FlowTaskMapper flowTaskMapper;

    @Autowired
    private RuntimeService runtimeService;

    @Autowired
    private TaskService flowableTaskService;

    /**
     * 每天凌晨 2 点执行一致性巡检
     */
    @Scheduled(cron = "0 0 2 * * ?")
    public void scheduledCheck() {
        log.info("开始 Flowable 数据一致性巡检...");
        Map<String, Object> result = checkAll();
        log.info("Flowable 数据一致性巡检完成: {}", result);
    }

    /**
     * 执行全量一致性检查
     *
     * @return 检查结果统计
     */
    public Map<String, Object> checkAll() {
        int ghostInstances = checkGhostInstances();
        int zombieInstances = checkZombieInstances();
        int ghostTasks = checkGhostTasks();
        int zombieTasks = checkZombieTasks();

        int totalIssues = ghostInstances + zombieInstances + ghostTasks + zombieTasks;
        if (totalIssues > 0) {
            log.warn("[数据一致性告警] 发现 {} 处不一致: ghostInstances={}, zombieInstances={}, ghostTasks={}, zombieTasks={}",
                    totalIssues, ghostInstances, zombieInstances, ghostTasks, zombieTasks);
        }

        return Map.of(
                "ghostInstances", ghostInstances,
                "zombieInstances", zombieInstances,
                "ghostTasks", ghostTasks,
                "zombieTasks", zombieTasks,
                "totalIssues", totalIssues,
                "checkTime", LocalDateTime.now().toString()
        );
    }

    /**
     * 检查幽灵实例：本地状态=进行中，但 Flowable 中已不存在
     */
    private int checkGhostInstances() {
        LambdaQueryWrapper<FlowInstance> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FlowInstance::getStatus, 1);
        List<FlowInstance> runningInstances = flowInstanceMapper.selectList(wrapper);

        int count = 0;
        for (FlowInstance inst : runningInstances) {
            try {
                long runtimeCount = runtimeService.createProcessInstanceQuery()
                        .processInstanceId(inst.getProcessInstanceId())
                        .count();
                if (runtimeCount == 0) {
                    log.warn("[幽灵实例] id={}, processInstanceId={}, title={}, 本地状态=进行中但Flowable中不存在",
                            inst.getId(), inst.getProcessInstanceId(), inst.getTitle());
                    count++;
                }
            } catch (Exception e) {
                log.debug("检查实例 {} 时异常: {}", inst.getId(), e.getMessage());
            }
        }
        return count;
    }

    /**
     * 检查僵尸实例：Flowable 中仍在运行，但本地状态非进行中
     */
    private int checkZombieInstances() {
        Set<String> flowableRunningIds = runtimeService.createProcessInstanceQuery()
                .list().stream()
                .map(pi -> pi.getId())
                .collect(Collectors.toSet());

        LambdaQueryWrapper<FlowInstance> wrapper = new LambdaQueryWrapper<>();
        wrapper.ne(FlowInstance::getStatus, 1)
                .isNotNull(FlowInstance::getProcessInstanceId);
        List<FlowInstance> nonRunningInstances = flowInstanceMapper.selectList(wrapper);

        int count = 0;
        for (FlowInstance inst : nonRunningInstances) {
            if (flowableRunningIds.contains(inst.getProcessInstanceId())) {
                log.warn("[僵尸实例] id={}, processInstanceId={}, 本地状态={}但Flowable中仍在运行",
                        inst.getId(), inst.getProcessInstanceId(), inst.getStatus());
                count++;
            }
        }
        return count;
    }

    /**
     * 检查幽灵任务：本地状态=待办理/已拾取，但 Flowable 中已不存在
     */
    private int checkGhostTasks() {
        LambdaQueryWrapper<FlowTask> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(FlowTask::getStatus, 1, 2);
        List<FlowTask> activeTasks = flowTaskMapper.selectList(wrapper);

        int count = 0;
        for (FlowTask task : activeTasks) {
            try {
                long flowableCount = flowableTaskService.createTaskQuery()
                        .taskId(task.getTaskId())
                        .count();
                if (flowableCount == 0) {
                    log.warn("[幽灵任务] id={}, taskId={}, taskName={}, 本地状态={}但Flowable中不存在",
                            task.getId(), task.getTaskId(), task.getTaskName(), task.getStatus());
                    count++;
                }
            } catch (Exception e) {
                log.debug("检查任务 {} 时异常: {}", task.getId(), e.getMessage());
            }
        }
        return count;
    }

    /**
     * 检查僵尸任务：Flowable 中仍活跃，但本地状态非进行中
     */
    private int checkZombieTasks() {
        Set<String> flowableTaskIds = flowableTaskService.createTaskQuery()
                .list().stream()
                .map(t -> t.getId())
                .collect(Collectors.toSet());

        LambdaQueryWrapper<FlowTask> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FlowTask::getStatus, 0)
                .isNotNull(FlowTask::getTaskId);
        List<FlowTask> completedTasks = flowTaskMapper.selectList(wrapper);

        int count = 0;
        for (FlowTask task : completedTasks) {
            if (flowableTaskIds.contains(task.getTaskId())) {
                log.warn("[僵尸任务] id={}, taskId={}, 本地状态=已完成但Flowable中仍活跃",
                        task.getId(), task.getTaskId());
                count++;
            }
        }
        return count;
    }

    /**
     * 执行全量一致性修复
     * <p>
     * 修复策略：
     * 1. 幽灵实例：本地=进行中但 Flowable 已不存在 → 本地状态置为已终止(3)
     * 2. 僵尸实例：Flowable 仍运行但本地非进行中 → 本地状态置为进行中(1)
     * 3. 幽灵任务：本地=待办/已拾取但 Flowable 已不存在 → 本地状态置为已完成(0)
     * 4. 僵尸任务：Flowable 仍活跃但本地=已完成 → 本地状态置为待办理(1)
     *
     * @return 修复结果统计
     */
    public Map<String, Object> repairAll() {
        int repairedGhostInstances = repairGhostInstances();
        int repairedZombieInstances = repairZombieInstances();
        int repairedGhostTasks = repairGhostTasks();
        int repairedZombieTasks = repairZombieTasks();

        int totalRepaired = repairedGhostInstances + repairedZombieInstances
                + repairedGhostTasks + repairedZombieTasks;

        log.info("[一致性修复] 共修复 {} 处: ghostInstances={}, zombieInstances={}, ghostTasks={}, zombieTasks={}",
                totalRepaired, repairedGhostInstances, repairedZombieInstances,
                repairedGhostTasks, repairedZombieTasks);

        return Map.of(
                "repairedGhostInstances", repairedGhostInstances,
                "repairedZombieInstances", repairedZombieInstances,
                "repairedGhostTasks", repairedGhostTasks,
                "repairedZombieTasks", repairedZombieTasks,
                "totalRepaired", totalRepaired,
                "repairTime", LocalDateTime.now().toString()
        );
    }

    /** 修复幽灵实例：本地进行中但 Flowable 已不存在 → 置为已终止(3) */
    private int repairGhostInstances() {
        LambdaQueryWrapper<FlowInstance> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FlowInstance::getStatus, 1);
        List<FlowInstance> runningInstances = flowInstanceMapper.selectList(wrapper);

        int count = 0;
        for (FlowInstance inst : runningInstances) {
            try {
                long runtimeCount = runtimeService.createProcessInstanceQuery()
                        .processInstanceId(inst.getProcessInstanceId())
                        .count();
                if (runtimeCount == 0) {
                    LambdaUpdateWrapper<FlowInstance> update = new LambdaUpdateWrapper<>();
                    update.eq(FlowInstance::getId, inst.getId())
                          .set(FlowInstance::getStatus, 3)
                          .set(FlowInstance::getEndTime, LocalDateTime.now());
                    flowInstanceMapper.update(null, update);
                    log.info("[修复幽灵实例] id={}, processInstanceId={} → 状态置为已终止",
                            inst.getId(), inst.getProcessInstanceId());
                    count++;
                }
            } catch (Exception e) {
                log.error("修复幽灵实例失败: id={}", inst.getId(), e);
            }
        }
        return count;
    }

    /** 修复僵尸实例：Flowable 仍运行但本地非进行中 → 置为进行中(1) */
    private int repairZombieInstances() {
        Set<String> flowableRunningIds = runtimeService.createProcessInstanceQuery()
                .list().stream()
                .map(pi -> pi.getId())
                .collect(Collectors.toSet());

        LambdaQueryWrapper<FlowInstance> wrapper = new LambdaQueryWrapper<>();
        wrapper.ne(FlowInstance::getStatus, 1)
                .isNotNull(FlowInstance::getProcessInstanceId);
        List<FlowInstance> nonRunningInstances = flowInstanceMapper.selectList(wrapper);

        int count = 0;
        for (FlowInstance inst : nonRunningInstances) {
            if (flowableRunningIds.contains(inst.getProcessInstanceId())) {
                LambdaUpdateWrapper<FlowInstance> update = new LambdaUpdateWrapper<>();
                update.eq(FlowInstance::getId, inst.getId())
                      .set(FlowInstance::getStatus, 1);
                flowInstanceMapper.update(null, update);
                log.info("[修复僵尸实例] id={}, processInstanceId={} → 状态置为进行中",
                        inst.getId(), inst.getProcessInstanceId());
                count++;
            }
        }
        return count;
    }

    /** 修复幽灵任务：本地待办/已拾取但 Flowable 已不存在 → 置为已完成(0) */
    private int repairGhostTasks() {
        LambdaQueryWrapper<FlowTask> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(FlowTask::getStatus, 1, 2);
        List<FlowTask> activeTasks = flowTaskMapper.selectList(wrapper);

        int count = 0;
        for (FlowTask task : activeTasks) {
            try {
                long flowableCount = flowableTaskService.createTaskQuery()
                        .taskId(task.getTaskId())
                        .count();
                if (flowableCount == 0) {
                    LambdaUpdateWrapper<FlowTask> update = new LambdaUpdateWrapper<>();
                    update.eq(FlowTask::getId, task.getId())
                          .set(FlowTask::getStatus, 0)
                          .set(FlowTask::getEndTime, LocalDateTime.now());
                    flowTaskMapper.update(null, update);
                    log.info("[修复幽灵任务] id={}, taskId={} → 状态置为已完成",
                            task.getId(), task.getTaskId());
                    count++;
                }
            } catch (Exception e) {
                log.error("修复幽灵任务失败: id={}", task.getId(), e);
            }
        }
        return count;
    }

    /** 修复僵尸任务：Flowable 仍活跃但本地已完成 → 置为待办理(1) */
    private int repairZombieTasks() {
        Set<String> flowableTaskIds = flowableTaskService.createTaskQuery()
                .list().stream()
                .map(t -> t.getId())
                .collect(Collectors.toSet());

        LambdaQueryWrapper<FlowTask> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FlowTask::getStatus, 0)
                .isNotNull(FlowTask::getTaskId);
        List<FlowTask> completedTasks = flowTaskMapper.selectList(wrapper);

        int count = 0;
        for (FlowTask task : completedTasks) {
            if (flowableTaskIds.contains(task.getTaskId())) {
                LambdaUpdateWrapper<FlowTask> update = new LambdaUpdateWrapper<>();
                update.eq(FlowTask::getId, task.getId())
                      .set(FlowTask::getStatus, 1)
                      .set(FlowTask::getEndTime, null);
                flowTaskMapper.update(null, update);
                log.info("[修复僵尸任务] id={}, taskId={} → 状态置为待办理",
                        task.getId(), task.getTaskId());
                count++;
            }
        }
        return count;
    }
}
