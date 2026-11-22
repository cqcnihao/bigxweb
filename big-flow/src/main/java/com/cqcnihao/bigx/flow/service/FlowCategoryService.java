package com.cqcnihao.bigx.flow.service;

import com.baomidou.mybatisplus.extension.repository.IRepository;
import com.cqcnihao.bigx.flow.entity.FlowCategory;

import java.util.List;

/**
 * 流程分类服务接口
 * 
 * @author bigweb
 */
public interface FlowCategoryService extends IRepository<FlowCategory> {

    /**
     * 查询所有启用的分类
     * 
     * @return 分类列表
     */
    List<FlowCategory> listEnabled();

    /**
     * 创建分类
     * 
     * @param category 分类
     * @return 分类
     */
    FlowCategory createCategory(FlowCategory category);

    /**
     * 更新分类
     * 
     * @param category 分类
     * @return 分类
     */
    FlowCategory updateCategory(FlowCategory category);

    /**
     * 删除分类
     * 
     * @param id 分类ID
     */
    void deleteCategory(Long id);

    /**
     * 启用/禁用分类
     * 
     * @param id 分类ID
     * @param status 状态
     */
    void updateStatus(Long id, Integer status);
}
