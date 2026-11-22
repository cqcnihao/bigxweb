package com.cqcnihao.bigx.flow.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.repository.IRepository;
import com.cqcnihao.bigx.flow.dto.StartProcessRequest;
import com.cqcnihao.bigx.flow.entity.FlowApproval;
import com.cqcnihao.bigx.flow.entity.FlowInstance;
import com.cqcnihao.bigx.flow.vo.ProcessDiagramVO;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 流程实例服务接口
 * 
 * @author bigweb
 */
public interface FlowInstanceService extends IRepository<FlowInstance> {

    /**
     * 启动流程实例
     * 
     * @param request 启动请求
     * @return 流程实例
     */
    FlowInstance startProcess(StartProcessRequest request);

    /**
     * 查询流程实例列表
     * 
     * @param flowDefinitionId 流程定义ID
     * @param status 状态
     * @param startUserId 发起人ID
     * @return 流程实例列表
     */
    List<FlowInstance> listInstances(Long flowDefinitionId, Integer status, Long startUserId);

    /**
     * 分页查询流程实例列表
     * 
     * @param pageNum 页码（从1开始）
     * @param pageSize 每页大小
     * @param flowDefinitionId 流程定义ID
     * @param status 状态
     * @param startUserId 发起人ID
     * @return 分页结果
     */
    IPage<FlowInstance> pageInstances(int pageNum, int pageSize, Long flowDefinitionId, Integer status, Long startUserId);

    /**
     * 查询我的流程实例（发起的）
     * 
     * @param userId 用户ID
     * @param status 状态
     * @return 流程实例列表
     */
    List<FlowInstance> myInstances(Long userId, Integer status);

    /**
     * 终止流程实例
     * 
     * @param id 流程实例ID
     * @param reason 终止原因
     */
    void terminate(Long id, String reason);

    /**
     * 挂起流程实例
     * 
     * @param id 流程实例ID
     */
    void suspend(Long id);

    /**
     * 恢复流程实例
     * 
     * @param id 流程实例ID
     */
    void resume(Long id);

    /**
     * 获取流程图（含当前节点高亮信息）
     * 
     * @param processInstanceId 流程实例ID
     * @return 流程图VO
     */
    ProcessDiagramVO getProcessDiagram(Long processInstanceId);

    /**
     * 获取流程实例的审批记录
     * 
     * @param instanceId 流程实例ID
     * @return 审批记录列表
     */
    List<FlowApproval> getApprovalHistory(Long instanceId);

    /**
     * 催办流程实例
     *
     * @param instanceId 流程实例ID
     * @param urgerId 催办人ID
     * @param urgerName 催办人姓名
     * @param message 催办留言
     */
    void urge(Long instanceId, String urgerId, String urgerName, String message);

    /**
     * 撤回流程实例（仅限未审批的流程）
     *
     * @param instanceId 流程实例ID
     * @param userId 操作人ID
     * @param reason 撤回原因
     */
    void withdraw(Long instanceId, String userId, String reason);

    /**
     * 分页查询流程实例（支持时间范围）
     *
     * @param pageNum      页码
     * @param pageSize     每页大小
     * @param flowDefinitionId 流程定义ID
     * @param status       状态
     * @param startUserId  发起人ID
     * @param startTimeFrom 开始时间起
     * @param startTimeTo   开始时间止
     * @return 分页结果
     */
    IPage<FlowInstance> pageInstances(int pageNum, int pageSize, Long flowDefinitionId, Integer status,
                                       Long startUserId, LocalDateTime startTimeFrom, LocalDateTime startTimeTo);

    /**
     * 全局搜索流程实例（按标题、业务主键、发起人姓名模糊匹配）
     *
     * @param pageNum  页码
     * @param pageSize 每页大小
     * @param keyword  搜索关键词
     * @param status   状态（可选）
     * @return 分页结果
     */
    IPage<FlowInstance> searchInstances(int pageNum, int pageSize, String keyword, Integer status);
}
