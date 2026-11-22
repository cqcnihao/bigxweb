package com.cqcnihao.bigx.flow.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.repository.IRepository;
import com.cqcnihao.bigx.flow.dto.AddGroupMembersRequest;
import com.cqcnihao.bigx.flow.dto.CreateCandidateGroupRequest;
import com.cqcnihao.bigx.flow.dto.UpdateCandidateGroupRequest;
import com.cqcnihao.bigx.flow.entity.FlowCandidateGroup;

import java.util.List;

/**
 * 流程候选组服务接口
 * 
 * @author bigweb
 */
public interface FlowCandidateGroupService extends IRepository<FlowCandidateGroup> {

    /**
     * 分页查询候选组列表
     * 
     * @param pageNum 页码
     * @param pageSize 每页大小
     * @param keyword 关键词（搜索组编码或组名称）
     * @return 分页结果
     */
    IPage<FlowCandidateGroup> pageGroups(int pageNum, int pageSize, String keyword);

    /**
     * 创建候选组
     * 
     * @param request 创建请求
     * @param userId 创建人ID
     * @param userName 创建人姓名
     * @return 候选组ID
     */
    Long createGroup(CreateCandidateGroupRequest request, Long userId, String userName);

    /**
     * 更新候选组
     * 
     * @param request 更新请求
     * @param userId 更新人ID
     * @param userName 更新人姓名
     */
    void updateGroup(UpdateCandidateGroupRequest request, Long userId, String userName);

    /**
     * 删除候选组（级联删除成员）
     * 
     * @param id 候选组ID
     */
    void deleteGroup(Long id);

    /**
     * 启用/禁用候选组
     * 
     * @param id 候选组ID
     * @param status 状态：0-禁用，1-启用
     */
    void toggleStatus(Long id, Integer status);

    /**
     * 查询候选组的成员列表
     * 
     * @param groupId 候选组ID
     * @return 成员用户ID列表
     */
    List<String> getGroupMembers(Long groupId);

    /**
     * 添加组成员
     * 
     * @param request 添加成员请求
     * @param userId 操作人ID
     */
    void addMembers(AddGroupMembersRequest request, Long userId);

    /**
     * 移除组成员
     * 
     * @param groupId 候选组ID
     * @param userIds 要移除的用户ID列表
     */
    void removeMembers(Long groupId, List<String> userIds);
}
