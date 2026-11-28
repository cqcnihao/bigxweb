package com.cqcnihao.bigx.flow.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.repository.AbstractRepository;
import com.cqcnihao.bigx.flow.entity.FlowCandidateGroup;
import com.cqcnihao.bigx.flow.entity.FlowCandidateGroupMember;
import com.cqcnihao.bigx.flow.mapper.FlowCandidateGroupMapper;
import com.cqcnihao.bigx.flow.mapper.FlowCandidateGroupMemberMapper;
import com.cqcnihao.bigx.flow.service.FlowCandidateGroupMemberService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 流程候选组成员服务实现
 * 
 * @author bigweb
 */
@Slf4j
@Service
public class FlowCandidateGroupMemberServiceImpl extends AbstractRepository<FlowCandidateGroupMemberMapper, FlowCandidateGroupMember>
        implements FlowCandidateGroupMemberService {
    private final FlowCandidateGroupMemberMapper baseMapper;

    @Autowired
    private FlowCandidateGroupMapper candidateGroupMapper;

    public FlowCandidateGroupMemberServiceImpl(FlowCandidateGroupMemberMapper baseMapper) {
        this.baseMapper = baseMapper;
    }

    @Override
    public FlowCandidateGroupMemberMapper getBaseMapper() {
        return baseMapper;
    }

    @Override
    public boolean saveBatch(java.util.Collection<FlowCandidateGroupMember> entityList, int batchSize) {
        entityList.forEach(this::save);
        return true;
    }

    @Override
    public boolean saveOrUpdateBatch(java.util.Collection<FlowCandidateGroupMember> entityList, int batchSize) {
        entityList.forEach(this::saveOrUpdate);
        return true;
    }

    @Override
    public boolean updateBatchById(java.util.Collection<FlowCandidateGroupMember> entityList, int batchSize) {
        entityList.forEach(this::updateById);
        return true;
    }

    @Override
    public List<FlowCandidateGroupMember> listByGroupId(Long groupId) {
        LambdaQueryWrapper<FlowCandidateGroupMember> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FlowCandidateGroupMember::getGroupId, groupId)
                .eq(FlowCandidateGroupMember::getStatus, 1); // 只查询启用的成员
        return list(wrapper);
    }

    @Override
    public boolean isMemberExists(Long groupId, String userId) {
        LambdaQueryWrapper<FlowCandidateGroupMember> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FlowCandidateGroupMember::getGroupId, groupId)
                .eq(FlowCandidateGroupMember::getUserId, userId);
        return count(wrapper) > 0;
    }

    @Override
    public void removeByGroupId(Long groupId) {
        LambdaQueryWrapper<FlowCandidateGroupMember> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FlowCandidateGroupMember::getGroupId, groupId);
        remove(wrapper);
        log.info("删除组所有成员成功: groupId={}", groupId);
    }

    @Override
    public void removeByGroupIdAndUserIds(Long groupId, List<String> userIds) {
        LambdaQueryWrapper<FlowCandidateGroupMember> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FlowCandidateGroupMember::getGroupId, groupId)
                .in(FlowCandidateGroupMember::getUserId, userIds);
        remove(wrapper);
        log.info("删除组指定成员成功: groupId={}, count={}", groupId, userIds.size());
    }

    @Override
    public List<String> listGroupCodesByUserId(String userId) {
        LambdaQueryWrapper<FlowCandidateGroupMember> memberWrapper = new LambdaQueryWrapper<>();
        memberWrapper.eq(FlowCandidateGroupMember::getUserId, userId)
                .eq(FlowCandidateGroupMember::getStatus, 1);
        List<FlowCandidateGroupMember> members = list(memberWrapper);
        if (members.isEmpty()) {
            return Collections.emptyList();
        }

        List<Long> groupIds = members.stream()
                .map(FlowCandidateGroupMember::getGroupId)
                .collect(Collectors.toList());

        LambdaQueryWrapper<FlowCandidateGroup> groupWrapper = new LambdaQueryWrapper<>();
        groupWrapper.in(FlowCandidateGroup::getId, groupIds)
                .eq(FlowCandidateGroup::getStatus, 1);
        List<FlowCandidateGroup> groups = candidateGroupMapper.selectList(groupWrapper);

        return groups.stream()
                .map(FlowCandidateGroup::getGroupCode)
                .collect(Collectors.toList());
    }
}