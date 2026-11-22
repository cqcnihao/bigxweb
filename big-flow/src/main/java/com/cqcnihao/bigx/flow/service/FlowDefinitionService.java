package com.cqcnihao.bigx.flow.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.repository.IRepository;
import com.cqcnihao.bigx.flow.entity.FlowDefinition;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * 流程定义服务接口
 * 
 * @author bigweb
 */
public interface FlowDefinitionService extends IRepository<FlowDefinition> {

    /**
     * 查询流程定义列表
     * 
     * @param flowName 流程名称
     * @param category 流程分类
     * @param status 状态
     * @return 流程定义列表
     */
    List<FlowDefinition> list(String flowName, String category, Integer status);

    /**
     * 分页查询流程定义列表
     * 
     * @param pageNum 页码（从1开始）
     * @param pageSize 每页大小
     * @param flowName 流程名称（模糊）
     * @param category 流程分类
     * @param status 状态
     * @return 分页结果
     */
    IPage<FlowDefinition> page(int pageNum, int pageSize, String flowName, String category, Integer status);

    /**
     * 创建流程定义
     * 
     * @param definition 流程定义
     * @return 流程定义
     */
    FlowDefinition create(FlowDefinition definition);

    /**
     * 更新流程定义
     * 
     * @param definition 流程定义
     * @return 流程定义
     */
    FlowDefinition update(FlowDefinition definition);

    /**
     * 删除流程定义
     * 
     * @param id 流程定义ID
     */
    void delete(Long id);

    /**
     * 批量删除流程定义
     *
     * @param ids 流程定义ID列表
     * @return 成功删除数量
     */
    int batchDelete(List<Long> ids);

    /**
     * 发布流程定义
     * 
     * @param id 流程定义ID
     */
    void publish(Long id);

    /**
     * 停用流程定义
     * 
     * @param id 流程定义ID
     */
    void suspend(Long id);

    /**
     * 恢复（重新启用）已停用的流程定义
     * 
     * @param id 流程定义ID
     */
    void resume(Long id);

    /**
     * 上传BPMN文件
     * 
     * @param file BPMN文件
     * @return 文件路径
     */
    String uploadBpmnFile(MultipartFile file);

    /**
     * 获取已部署的 BPMN XML
     *
     * @param definitionId 流程定义ID
     * @return XML 字节数组
     */
    byte[] getDeployedBpmnXml(Long definitionId);

    /**
     * 克隆流程定义（复制为新草稿）
     *
     * @param sourceId    源流程定义ID
     * @param newFlowName 新流程名称
     * @param newFlowCode 新流程编码
     * @return 新的流程定义
     */
    FlowDefinition clone(Long sourceId, String newFlowName, String newFlowCode);
}
