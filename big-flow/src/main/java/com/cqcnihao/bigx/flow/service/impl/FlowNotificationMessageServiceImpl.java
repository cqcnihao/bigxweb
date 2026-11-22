package com.cqcnihao.bigx.flow.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.repository.AbstractRepository;
import com.cqcnihao.bigx.flow.entity.FlowNotification;
import com.cqcnihao.bigx.flow.mapper.FlowNotificationMapper;
import com.cqcnihao.bigx.flow.service.FlowNotificationMessageService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

/**
 * 消息中心服务实现
 *
 * @author bigweb
 */
@Slf4j
@Service
public class FlowNotificationMessageServiceImpl
        extends AbstractRepository<FlowNotificationMapper, FlowNotification>
        implements FlowNotificationMessageService {
    private final FlowNotificationMapper baseMapper;

    public FlowNotificationMessageServiceImpl(FlowNotificationMapper baseMapper) {
        this.baseMapper = baseMapper;
    }

    @Override
    public FlowNotificationMapper getBaseMapper() {
        return baseMapper;
    }

    @Override
    public boolean saveBatch(java.util.Collection<FlowNotification> entityList, int batchSize) {
        entityList.forEach(this::save);
        return true;
    }

    @Override
    public boolean saveOrUpdateBatch(java.util.Collection<FlowNotification> entityList, int batchSize) {
        entityList.forEach(this::saveOrUpdate);
        return true;
    }

    @Override
    public boolean updateBatchById(java.util.Collection<FlowNotification> entityList, int batchSize) {
        entityList.forEach(this::updateById);
        return true;
    }

    @Override
    public IPage<FlowNotification> pageByUser(String userId, int pageNum, int pageSize, String type) {
        LambdaQueryWrapper<FlowNotification> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FlowNotification::getReceiverUserId, userId);
        if (type != null && !type.isBlank()) {
            wrapper.eq(FlowNotification::getType, type);
        }
        wrapper.orderByDesc(FlowNotification::getSendTime);
        return page(new Page<>(pageNum, pageSize), wrapper);
    }

    @Override
    public void markRead(Long notificationId, String userId) {
        LambdaUpdateWrapper<FlowNotification> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FlowNotification::getId, notificationId)
                .eq(FlowNotification::getReceiverUserId, userId)
                .set(FlowNotification::getReadStatus, 1);
        update(wrapper);
    }

    @Override
    public void markAllRead(String userId) {
        LambdaUpdateWrapper<FlowNotification> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FlowNotification::getReceiverUserId, userId)
                .eq(FlowNotification::getReadStatus, 0)
                .set(FlowNotification::getReadStatus, 1);
        update(wrapper);
        log.debug("用户 {} 已标记全部通知为已读", userId);
    }

    @Override
    public long countUnread(String userId) {
        LambdaQueryWrapper<FlowNotification> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FlowNotification::getReceiverUserId, userId)
                .eq(FlowNotification::getReadStatus, 0);
        return count(wrapper);
    }

    @Override
    public void saveNotification(FlowNotification notification) {
        if (notification.getSendTime() == null) {
            notification.setSendTime(LocalDateTime.now());
        }
        if (notification.getReadStatus() == null) {
            notification.setReadStatus(0);
        }
        if (notification.getCreateTime() == null) {
            notification.setCreateTime(LocalDateTime.now());
        }
        try {
            save(notification);
        } catch (Exception e) {
            log.error("保存通知记录失败: receiver={}, title={}", notification.getReceiverUserId(), notification.getTitle(), e);
        }
    }

    @Override
    public void deleteNotification(Long notificationId, String userId) {
        LambdaQueryWrapper<FlowNotification> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FlowNotification::getId, notificationId)
                .eq(FlowNotification::getReceiverUserId, userId);
        int count = baseMapper.delete(wrapper);
        if (count == 0) {
            log.debug("删除通知失败（不存在或无权删除）: id={}, userId={}", notificationId, userId);
        }
    }
}