package com.cqcnihao.bigx.flow.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.repository.AbstractRepository;
import com.cqcnihao.bigx.flow.entity.FlowApproval;
import com.cqcnihao.bigx.flow.mapper.FlowApprovalMapper;
import com.cqcnihao.bigx.flow.service.FlowApprovalService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 流程审批记录服务实现
 * 
 * @author bigweb
 */
@Slf4j
@Service
public class FlowApprovalServiceImpl extends AbstractRepository<FlowApprovalMapper, FlowApproval>
        implements FlowApprovalService {
    private final FlowApprovalMapper baseMapper;

    public FlowApprovalServiceImpl(FlowApprovalMapper baseMapper) {
        this.baseMapper = baseMapper;
    }

    @Override
    public FlowApprovalMapper getBaseMapper() {
        return baseMapper;
    }

    @Override
    public boolean saveBatch(java.util.Collection<FlowApproval> entityList, int batchSize) {
        entityList.forEach(this::save);
        return true;
    }

    @Override
    public boolean saveOrUpdateBatch(java.util.Collection<FlowApproval> entityList, int batchSize) {
        entityList.forEach(this::saveOrUpdate);
        return true;
    }

    @Override
    public boolean updateBatchById(java.util.Collection<FlowApproval> entityList, int batchSize) {
        entityList.forEach(this::updateById);
        return true;
    }

    @Override
    public List<FlowApproval> listByInstanceId(Long flowInstanceId) {
        LambdaQueryWrapper<FlowApproval> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FlowApproval::getFlowInstanceId, flowInstanceId)
                .orderByAsc(FlowApproval::getCreateTime);
        return list(wrapper);
    }

    @Override
    public List<FlowApproval> listByTaskId(Long flowTaskId) {
        LambdaQueryWrapper<FlowApproval> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FlowApproval::getFlowTaskId, flowTaskId)
                .orderByAsc(FlowApproval::getCreateTime);
        return list(wrapper);
    }

    @Override
    public List<FlowApproval> listByAssignee(String assignee) {
        LambdaQueryWrapper<FlowApproval> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FlowApproval::getAssignee, assignee)
                .orderByDesc(FlowApproval::getCreateTime);
        return list(wrapper);
    }
}