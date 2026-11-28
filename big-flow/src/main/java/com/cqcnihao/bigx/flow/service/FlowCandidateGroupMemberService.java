package com.cqcnihao.bigx.flow.service;

import com.baomidou.mybatisplus.extension.repository.IRepository;
import com.cqcnihao.bigx.flow.entity.FlowCandidateGroupMember;

import java.util.List;

/**
 * 流程候选组成员服务接口
 * 
 * @author bigweb
 */
public interface FlowCandidateGroupMemberService extends IRepository<FlowCandidateGroupMember> {

    /**
     * 根据组ID查询成员列表
     * 
     * @param groupId 组ID
     * @return 成员列表
     */
    List<FlowCandidateGroupMember> listByGroupId(Long groupId);

    /**
     * 检查用户是否已是组成员
     * 
     * @param groupId 组ID
     * @param userId 用户ID
     * @return true-已存在，false-不存在
     */
    boolean isMemberExists(Long groupId, String userId);

    /**
     * 删除指定组的所有成员
     * 
     * @param groupId 组ID
     */
    void removeByGroupId(Long groupId);

    /**
     * 删除指定组的指定成员
     * 
     * @param groupId 组ID
     * @param userIds 用户ID列表
     */
    void removeByGroupIdAndUserIds(Long groupId, List<String> userIds);

    /**
     * 根据用户ID查询其所属的所有启用候选组的组编码
     *
     * @param userId 用户ID
     * @return 候选组编码列表
     */
    List<String> listGroupCodesByUserId(String userId);
}