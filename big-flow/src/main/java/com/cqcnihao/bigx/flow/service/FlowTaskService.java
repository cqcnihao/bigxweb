package com.cqcnihao.bigx.flow.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.repository.IRepository;
import com.cqcnihao.bigx.flow.dto.AddSignRequest;
import com.cqcnihao.bigx.flow.dto.BatchCompleteTaskRequest;
import com.cqcnihao.bigx.flow.dto.CompleteTaskRequest;
import com.cqcnihao.bigx.flow.dto.RejectRequest;
import com.cqcnihao.bigx.flow.dto.TransferTaskRequest;
import com.cqcnihao.bigx.flow.entity.FlowTask;
import com.cqcnihao.bigx.flow.vo.BatchOperationResult;

import java.util.List;

/**
 * 流程任务服务接口
 * 
 * @author bigweb
 */
public interface FlowTaskService extends IRepository<FlowTask> {

    /**
     * 查询待办任务列表
     * 
     * @param assignee 办理人
     * @return 任务列表
     */
    List<FlowTask> pendingTasks(String assignee);

    /**
     * 分页查询待办任务列表
     * 
     * @param pageNum 页码（从1开始）
     * @param pageSize 每页大小
     * @param assignee 办理人
     * @return 分页结果
     */
    IPage<FlowTask> pagePendingTasks(int pageNum, int pageSize, String assignee);

    /**
     * 分页查询已办任务列表
     * 
     * @param pageNum 页码（从1开始）
     * @param pageSize 每页大小
     * @param assignee 办理人
     * @return 分页结果
     */
    IPage<FlowTask> pageCompletedTasks(int pageNum, int pageSize, String assignee);

    /**
     * 查询可拾取任务列表（候选用户/候选组）
     * 
     * @param userId 用户ID
     * @return 任务列表
     */
    List<FlowTask> claimableTasks(String userId);

    /**
     * 分页查询可拾取任务列表（候选用户/候选组）
     *
     * @param pageNum 页码（从1开始）
     * @param pageSize 每页大小
     * @param userId 用户ID
     * @return 分页结果
     */
    IPage<FlowTask> pageClaimableTasks(int pageNum, int pageSize, String userId);

    /**
     * 查询已办任务列表
     * 
     * @param assignee 办理人
     * @return 任务列表
     */
    List<FlowTask> completedTasks(String assignee);

    /**
     * 查询流程实例的任务列表
     * 
     * @param flowInstanceId 流程实例ID
     * @return 任务列表
     */
    List<FlowTask> instanceTasks(Long flowInstanceId);

    /**
     * 拾取任务
     * 
     * @param taskId 任务ID
     * @param userId 拾取人
     * @param userName 拾取人姓名
     */
    void claimTask(String taskId, String userId, String userName);

    /**
     * 归还任务（取消拾取）
     * 
     * @param taskId 任务ID
     * @param userId 当前操作人（必须是当前任务的办理人）
     */
    void unclaimTask(String taskId, String userId);

    /**
     * 完成任务（审批）
     * 
     * @param request 完成请求
     * @param userId 当前用户ID
     * @param userName 当前用户姓名
     */
    void completeTask(CompleteTaskRequest request, String userId, String userName);

    /**
     * 转办任务
     * 
     * @param request 转办请求
     * @param userId 当前用户ID
     * @param userName 当前用户姓名
     */
    void transferTask(TransferTaskRequest request, String userId, String userName);

    /**
     * 委派任务
     * 
     * @param taskId 任务ID
     * @param targetUserId 目标用户
     * @param userId 当前用户ID
     * @param userName 当前用户姓名
     */
    void delegateTask(String taskId, String targetUserId, String userId, String userName);

    /**
     * 驳回到指定节点
     *
     * @param request 驳回请求
     * @param userId 当前用户ID
     * @param userName 当前用户姓名
     */
    void rejectToNode(RejectRequest request, String userId, String userName);

    /**
     * 加签（动态增加审批人）
     *
     * @param request 加签请求
     * @param userId 当前用户ID
     * @param userName 当前用户姓名
     */
    void addSign(AddSignRequest request, String userId, String userName);

    /**
     * 抄送/知会
     *
     * @param taskId 任务ID
     * @param userIds 抄送用户ID列表
     * @param senderName 发送人姓名
     */
    void ccToUsers(String taskId, String userIds, String senderName);

    /**
     * 批量完成任务（PC端通用版）
     * 支持批量同意、拒绝、转办等操作
     *
     * @param request 批量完成请求
     * @param userId 当前用户ID
     * @param userName 当前用户姓名
     * @return 批量操作结果
     */
    BatchOperationResult batchCompleteTask(BatchCompleteTaskRequest request, String userId, String userName);
}