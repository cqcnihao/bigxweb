package com.cqcnihao.bigx.flow.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.repository.IRepository;
import com.cqcnihao.bigx.flow.entity.FlowApprovalTemplate;

import java.util.List;

/**
 * 审批意见模板服务接口
 *
 * @author bigweb
 */
public interface FlowApprovalTemplateService extends IRepository<FlowApprovalTemplate> {

    /**
     * 分页查询模板
     *
     * @param pageNum      页码
     * @param pageSize     每页大小
     * @param templateName 模板名称（模糊）
     * @param category     分类
     * @return 分页结果
     */
    IPage<FlowApprovalTemplate> pageTemplates(int pageNum, int pageSize, String templateName, String category);

    /**
     * 根据分类查询模板列表
     *
     * @param category 分类
     * @param taskKey  节点Key（可选，null 表示仅查通用）
     * @return 模板列表
     */
    List<FlowApprovalTemplate> listByCategory(String category, String taskKey);

    /**
     * 创建模板
     *
     * @param template 模板
     * @return 模板
     */
    FlowApprovalTemplate createTemplate(FlowApprovalTemplate template);

    /**
     * 更新模板
     *
     * @param template 模板
     * @return 模板
     */
    FlowApprovalTemplate updateTemplate(FlowApprovalTemplate template);

    /**
     * 删除模板
     *
     * @param id 模板ID
     */
    void deleteTemplate(Long id);
}
