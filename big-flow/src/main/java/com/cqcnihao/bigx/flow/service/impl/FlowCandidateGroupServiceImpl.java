package com.cqcnihao.bigx.flow.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.repository.AbstractRepository;
import com.cqcnihao.bigx.core.exception.BusinessException;
import com.cqcnihao.bigx.flow.dto.AddGroupMembersRequest;
import com.cqcnihao.bigx.flow.dto.CreateCandidateGroupRequest;
import com.cqcnihao.bigx.flow.dto.UpdateCandidateGroupRequest;
import com.cqcnihao.bigx.flow.entity.FlowCandidateGroup;
import com.cqcnihao.bigx.flow.entity.FlowCandidateGroupMember;
import com.cqcnihao.bigx.flow.mapper.FlowCandidateGroupMapper;
import com.cqcnihao.bigx.flow.service.FlowCandidateGroupMemberService;
import com.cqcnihao.bigx.flow.service.FlowCandidateGroupService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 流程候选组服务实现
 * 
 * @author bigweb
 */
@Slf4j
@Service
public class FlowCandidateGroupServiceImpl extends AbstractRepository<FlowCandidateGroupMapper, FlowCandidateGroup>
        implements FlowCandidateGroupService {
    private final FlowCandidateGroupMapper baseMapper;

    public FlowCandidateGroupServiceImpl(FlowCandidateGroupMapper baseMapper) {
        this.baseMapper = baseMapper;
    }

    @Override
    public FlowCandidateGroupMapper getBaseMapper() {
        return baseMapper;
    }

    @Override
    public boolean saveBatch(java.util.Collection<FlowCandidateGroup> entityList, int batchSize) {
        entityList.forEach(this::save);
        return true;
    }

    @Override
    public boolean saveOrUpdateBatch(java.util.Collection<FlowCandidateGroup> entityList, int batchSize) {
        entityList.forEach(this::saveOrUpdate);
        return true;
    }

    @Override
    public boolean updateBatchById(java.util.Collection<FlowCandidateGroup> entityList, int batchSize) {
        entityList.forEach(this::updateById);
        return true;
    }

    @Autowired
    private FlowCandidateGroupMemberService memberService;

    @Override
    public IPage<FlowCandidateGroup> pageGroups(int pageNum, int pageSize, String keyword) {
        LambdaQueryWrapper<FlowCandidateGroup> wrapper = new LambdaQueryWrapper<>();
        
        if (keyword != null && !keyword.isEmpty()) {
            wrapper.and(w -> w.like(FlowCandidateGroup::getGroupCode, keyword)
                    .or()
                    .like(FlowCandidateGroup::getGroupName, keyword));
        }
        
        wrapper.orderByDesc(FlowCandidateGroup::getCreateTime);
        
        return page(new Page<>(pageNum, pageSize), wrapper);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createGroup(CreateCandidateGroupRequest request, Long userId, String userName) {
        // 检查组编码是否已存在
        LambdaQueryWrapper<FlowCandidateGroup> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FlowCandidateGroup::getGroupCode, request.getGroupCode());
        if (count(wrapper) > 0) {
            throw new BusinessException("409", "组编码已存在: " + request.getGroupCode());
        }

        FlowCandidateGroup group = new FlowCandidateGroup();
        group.setGroupCode(request.getGroupCode());
        group.setGroupName(request.getGroupName());
        group.setDescription(request.getDescription());
        group.setStatus(1); // 默认启用
        group.setCreateBy(userId);
        group.setCreateByName(userName);
        group.setRemark(request.getRemark());

        save(group);
        log.info("创建候选组成功: groupId={}, groupCode={}", group.getId(), group.getGroupCode());
        
        return group.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateGroup(UpdateCandidateGroupRequest request, Long userId, String userName) {
        FlowCandidateGroup group = getById(request.getId());
        if (group == null) {
            throw new BusinessException("404", "候选组不存在");
        }

        group.setGroupName(request.getGroupName());
        group.setDescription(request.getDescription());
        group.setUpdateBy(userId);
        group.setUpdateTime(LocalDateTime.now());
        group.setRemark(request.getRemark());

        updateById(group);
        log.info("更新候选组成功: groupId={}", group.getId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteGroup(Long id) {
        FlowCandidateGroup group = getById(id);
        if (group == null) {
            throw new BusinessException("404", "候选组不存在");
        }

        // 级联删除成员
        memberService.removeByGroupId(id);
        
        // 删除候选组
        removeById(id);
        log.info("删除候选组成功: groupId={}", id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void toggleStatus(Long id, Integer status) {
        FlowCandidateGroup group = getById(id);
        if (group == null) {
            throw new BusinessException("404", "候选组不存在");
        }

        if (status != 0 && status != 1) {
            throw new BusinessException("400", "状态值无效，必须为0或1");
        }

        group.setStatus(status);
        updateById(group);
        log.info("切换候选组状态成功: groupId={}, status={}", id, status);
    }

    @Override
    public List<String> getGroupMembers(Long groupId) {
        List<FlowCandidateGroupMember> members = memberService.listByGroupId(groupId);
        return members.stream()
                .map(FlowCandidateGroupMember::getUserId)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void addMembers(AddGroupMembersRequest request, Long userId) {
        FlowCandidateGroup group = getById(request.getGroupId());
        if (group == null) {
            throw new BusinessException("404", "候选组不存在");
        }

        for (String userUid : request.getUserIds()) {
            // 检查成员是否已存在
            if (memberService.isMemberExists(request.getGroupId(), userUid)) {
                log.warn("成员已存在，跳过: groupId={}, userId={}", request.getGroupId(), userUid);
                continue;
            }

            FlowCandidateGroupMember member = new FlowCandidateGroupMember();
            member.setGroupId(request.getGroupId());
            member.setUserId(userUid);
            
            // 设置用户姓名
            if (request.getUserNames() != null && request.getUserNames().containsKey(userUid)) {
                member.setUserName(request.getUserNames().get(userUid));
            }
            
            member.setStatus(1); // 默认启用
            memberService.save(member);
        }

        log.info("添加组成员成功: groupId={}, count={}", request.getGroupId(), request.getUserIds().size());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void removeMembers(Long groupId, List<String> userIds) {
        FlowCandidateGroup group = getById(groupId);
        if (group == null) {
            throw new BusinessException("404", "候选组不存在");
        }

        memberService.removeByGroupIdAndUserIds(groupId, userIds);
        log.info("移除组成员成功: groupId={}, count={}", groupId, userIds.size());
    }
}