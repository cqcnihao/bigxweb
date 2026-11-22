package com.cqcnihao.bigx.flow.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.repository.AbstractRepository;
import com.cqcnihao.bigx.core.exception.BusinessException;
import com.cqcnihao.bigx.flow.entity.FlowSlaConfig;
import com.cqcnihao.bigx.flow.entity.FlowTask;
import com.cqcnihao.bigx.flow.mapper.FlowSlaConfigMapper;
import com.cqcnihao.bigx.flow.service.FlowNotificationService;
import com.cqcnihao.bigx.flow.service.FlowSlaConfigService;
import com.cqcnihao.bigx.flow.service.FlowTaskService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * 流程 SLA 配置服务实现
 *
 * @author bigweb
 */
@Slf4j
@Service
public class FlowSlaConfigServiceImpl
        extends AbstractRepository<FlowSlaConfigMapper, FlowSlaConfig>
        implements FlowSlaConfigService {
    private final FlowSlaConfigMapper baseMapper;

    public FlowSlaConfigServiceImpl(FlowSlaConfigMapper baseMapper) {
        this.baseMapper = baseMapper;
    }

    @Override
    public FlowSlaConfigMapper getBaseMapper() {
        return baseMapper;
    }

    @Override
    public boolean saveBatch(java.util.Collection<FlowSlaConfig> entityList, int batchSize) {
        entityList.forEach(this::save);
        return true;
    }

    @Override
    public boolean saveOrUpdateBatch(java.util.Collection<FlowSlaConfig> entityList, int batchSize) {
        entityList.forEach(this::saveOrUpdate);
        return true;
    }

    @Override
    public boolean updateBatchById(java.util.Collection<FlowSlaConfig> entityList, int batchSize) {
        entityList.forEach(this::updateById);
        return true;
    }

    private static final int MAX_PAGE_SIZE = 200;

    @Autowired
    @Lazy
    private FlowTaskService flowTaskService;

    @Autowired
    private FlowNotificationService flowNotificationService;

    @Override
    public IPage<FlowSlaConfig> pageConfigs(int pageNum, int pageSize, Long flowDefinitionId, Integer enabled) {
        pageSize = Math.min(pageSize, MAX_PAGE_SIZE);
        LambdaQueryWrapper<FlowSlaConfig> wrapper = new LambdaQueryWrapper<>();
        if (flowDefinitionId != null) {
            wrapper.eq(FlowSlaConfig::getFlowDefinitionId, flowDefinitionId);
        }
        if (enabled != null) {
            wrapper.eq(FlowSlaConfig::getEnabled, enabled);
        }
        wrapper.orderByAsc(FlowSlaConfig::getFlowDefinitionId, FlowSlaConfig::getTaskKey);
        return page(new Page<>(pageNum, pageSize), wrapper);
    }

    @Override
    public List<FlowSlaConfig> listByDefinitionId(Long flowDefinitionId) {
        LambdaQueryWrapper<FlowSlaConfig> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FlowSlaConfig::getFlowDefinitionId, flowDefinitionId)
                .orderByAsc(FlowSlaConfig::getTaskKey);
        return list(wrapper);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public FlowSlaConfig createConfig(FlowSlaConfig config) {
        if (config.getFlowDefinitionId() == null) {
            throw new BusinessException("400", "流程定义ID不能为空");
        }
        if (config.getMaxHours() == null || config.getMaxHours() <= 0) {
            throw new BusinessException("400", "最大处理时长必须大于0");
        }
        config.setEnabled(config.getEnabled() != null ? config.getEnabled() : 1);
        if (config.getWarnBeforeHours() == null) {
            config.setWarnBeforeHours(0);
        }
        save(config);
        log.info("创建SLA配置成功: id={}, flowDefinitionId={}, maxHours={}", config.getId(), config.getFlowDefinitionId(), config.getMaxHours());
        return config;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public FlowSlaConfig updateConfig(FlowSlaConfig config) {
        FlowSlaConfig existing = getById(config.getId());
        if (existing == null) {
            throw new BusinessException("404", "SLA配置不存在");
        }
        updateById(config);
        log.info("更新SLA配置成功: id={}", config.getId());
        return getById(config.getId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteConfig(Long id) {
        FlowSlaConfig existing = getById(id);
        if (existing == null) {
            throw new BusinessException("404", "SLA配置不存在");
        }
        removeById(id);
        log.info("删除SLA配置成功: id={}", id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void toggleEnabled(Long id, Integer enabled) {
        FlowSlaConfig config = getById(id);
        if (config == null) {
            throw new BusinessException("404", "SLA配置不存在");
        }
        config.setEnabled(enabled);
        updateById(config);
        log.info("切换SLA配置启用状态: id={}, enabled={}", id, enabled);
    }

    /**
     * 每 30 分钟检查一次 SLA
     */
    @Scheduled(cron = "0 */30 * * * ?")
    public void scheduledSlaCheck() {
        log.info("定时 SLA 检查开始...");
        int alertCount = checkAndAlert();
        log.info("定时 SLA 检查完成，告警 {} 条", alertCount);
    }

    @Override
    public int checkAndAlert() {
        List<FlowSlaConfig> enabledConfigs = list(new LambdaQueryWrapper<FlowSlaConfig>()
                .eq(FlowSlaConfig::getEnabled, 1));

        if (enabledConfigs.isEmpty()) {
            return 0;
        }

        int alertCount = 0;
        LocalDateTime now = LocalDateTime.now();

        for (FlowSlaConfig sla : enabledConfigs) {
            try {
                alertCount += checkSingleSla(sla, now);
            } catch (Exception e) {
                log.error("SLA检查异常: slaId={}, error={}", sla.getId(), e.getMessage());
            }
        }

        return alertCount;
    }

    /**
     * 检查单个 SLA 配置
     */
    private int checkSingleSla(FlowSlaConfig sla, LocalDateTime now) {
        LambdaQueryWrapper<FlowTask> taskWrapper = new LambdaQueryWrapper<FlowTask>()
                .in(FlowTask::getStatus, 1, 2); // 待办理、已拾取

        if (sla.getTaskKey() != null && !sla.getTaskKey().isBlank()) {
            // 节点级 SLA
            taskWrapper.eq(FlowTask::getTaskKey, sla.getTaskKey());
        }

        List<FlowTask> activeTasks = flowTaskService.list(taskWrapper);
        int alertCount = 0;

        for (FlowTask task : activeTasks) {
            if (task.getStartTime() == null) continue;

            long hoursElapsed = ChronoUnit.HOURS.between(task.getStartTime(), now);
            int maxHours = sla.getMaxHours();
            int warnBefore = sla.getWarnBeforeHours() != null ? sla.getWarnBeforeHours() : 0;

            if (hoursElapsed >= maxHours) {
                // 已超时
                log.warn("SLA超时告警: taskId={}, taskName={}, elapsed={}h, max={}h",
                        task.getTaskId(), task.getTaskName(), hoursElapsed, maxHours);
                sendSlaAlert(sla, task, hoursElapsed, true);
                alertCount++;
            } else if (warnBefore > 0 && hoursElapsed >= (maxHours - warnBefore)) {
                // 即将超时预警
                log.info("SLA预警: taskId={}, taskName={}, elapsed={}h, max={}h",
                        task.getTaskId(), task.getTaskName(), hoursElapsed, maxHours);
                sendSlaAlert(sla, task, hoursElapsed, false);
                alertCount++;
            }
        }

        return alertCount;
    }

    /**
     * 发送 SLA 告警通知
     */
    private void sendSlaAlert(FlowSlaConfig sla, FlowTask task, long hoursElapsed, boolean isOverdue) {
        String title = isOverdue ? "【SLA超时告警】" : "【SLA预警】";
        String message = String.format("%s 任务「%s」已处理 %d 小时（SLA上限: %d 小时）",
                title, task.getTaskName(), hoursElapsed, sla.getMaxHours());

        // 通知办理人
        String assignee = task.getAssignee();
        if (assignee != null && !assignee.isBlank()) {
            try {
                flowNotificationService.sendNotification(assignee, title, message);
            } catch (Exception e) {
                log.error("发送SLA告警通知失败: assignee={}, error={}", assignee, e.getMessage());
            }
        }

        // 通知配置的额外接收人
        if (sla.getNotifyUsers() != null && !sla.getNotifyUsers().isBlank()) {
            String[] userIds = sla.getNotifyUsers().split(",");
            for (String userId : userIds) {
                userId = userId.trim();
                if (!userId.isEmpty() && !userId.equals(assignee)) {
                    try {
                        flowNotificationService.sendNotification(userId, title, message);
                    } catch (Exception e) {
                        log.error("发送SLA告警通知失败: userId={}, error={}", userId, e.getMessage());
                    }
                }
            }
        }
    }
}