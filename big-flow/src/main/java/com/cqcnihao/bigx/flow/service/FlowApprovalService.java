package com.cqcnihao.bigx.flow.service;

import com.baomidou.mybatisplus.extension.repository.IRepository;
import com.cqcnihao.bigx.flow.entity.FlowApproval;

import java.util.List;

/**
 * 流程审批记录服务接口
 * 
 * @author bigweb
 */
public interface FlowApprovalService extends IRepository<FlowApproval> {

    /**
     * 查询流程实例的审批记录
     * 
     * @param flowInstanceId 流程实例ID
     * @return 审批记录列表
     */
    List<FlowApproval> listByInstanceId(Long flowInstanceId);

    /**
     * 查询任务的审批记录
     * 
     * @param flowTaskId 任务ID
     * @return 审批记录列表
     */
    List<FlowApproval> listByTaskId(Long flowTaskId);

    /**
     * 查询用户的审批记录
     * 
     * @param assignee 办理人
     * @return 审批记录列表
     */
    List<FlowApproval> listByAssignee(String assignee);
}
