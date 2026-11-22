package com.cqcnihao.bigx.flow.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.repository.IRepository;
import com.cqcnihao.bigx.flow.entity.FlowFormDefinition;

import java.util.List;

/**
 * 流程表单设计器服务接口
 * 
 * @author bigweb
 */
public interface FlowFormDefinitionService extends IRepository<FlowFormDefinition> {

    /**
     * 查询表单列表
     * 
     * @param formName 表单名称
     * @param status 状态
     * @return 表单列表
     */
    List<FlowFormDefinition> listForms(String formName, Integer status);

    /**
     * 分页查询表单列表
     *
     * @param pageNum  页码
     * @param pageSize 每页大小
     * @param formName 表单名称（模糊）
     * @param status   状态
     * @return 分页结果
     */
    IPage<FlowFormDefinition> pageForms(int pageNum, int pageSize, String formName, Integer status);

    /**
     * 创建表单
     * 
     * @param form 表单定义
     * @return 表单
     */
    FlowFormDefinition createForm(FlowFormDefinition form);

    /**
     * 更新表单
     * 
     * @param form 表单定义
     * @return 表单
     */
    FlowFormDefinition updateForm(FlowFormDefinition form);

    /**
     * 发布表单
     * 
     * @param id 表单ID
     */
    void publishForm(Long id);

    /**
     * 根据流程定义ID获取关联表单
     * 
     * @param flowDefinitionId 流程定义ID
     * @return 表单定义
     */
    FlowFormDefinition getByFlowDefinitionId(Long flowDefinitionId);

    /**
     * 删除表单
     * 
     * @param id 表单ID
     */
    void deleteForm(Long id);
}
