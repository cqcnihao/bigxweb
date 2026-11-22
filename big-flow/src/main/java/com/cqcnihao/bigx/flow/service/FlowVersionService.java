package com.cqcnihao.bigx.flow.service;

import com.baomidou.mybatisplus.extension.repository.IRepository;
import com.cqcnihao.bigx.flow.entity.FlowVersion;

import java.util.List;

/**
 * 流程版本管理服务接口
 * 
 * @author bigweb
 */
public interface FlowVersionService extends IRepository<FlowVersion> {

    /**
     * 获取流程定义的所有版本
     * 
     * @param flowDefinitionId 流程定义ID
     * @return 版本列表
     */
    List<FlowVersion> listVersions(Long flowDefinitionId);

    /**
     * 获取当前激活版本
     * 
     * @param flowDefinitionId 流程定义ID
     * @return 版本
     */
    FlowVersion getActiveVersion(Long flowDefinitionId);

    /**
     * 发布新版本
     * 
     * @param flowDefinitionId 流程定义ID
     * @param description 版本描述
     * @param publishBy 发布人ID
     * @param publishByName 发布人姓名
     * @return 版本记录
     */
    FlowVersion publishVersion(Long flowDefinitionId, String description,
                                Long publishBy, String publishByName);

    /**
     * 回滚到指定版本
     * 
     * @param versionId 版本ID
     * @param operateBy 操作人ID
     * @param operateByName 操作人姓名
     */
    void rollbackToVersion(Long versionId, Long operateBy, String operateByName);

    /**
     * 比较两个版本的差异
     * 
     * @param versionId1 版本1 ID
     * @param versionId2 版本2 ID
     * @return 差异描述
     */
    String compareVersions(Long versionId1, Long versionId2);
}
