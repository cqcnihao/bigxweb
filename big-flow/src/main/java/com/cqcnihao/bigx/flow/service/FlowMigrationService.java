package com.cqcnihao.bigx.flow.service;

import java.util.List;
import java.util.Map;

/**
 * 流程迁移工具服务接口
 * 提供流程定义和实例的导入/导出/迁移能力
 * 
 * @author bigweb
 */
public interface FlowMigrationService {

    /**
     * 导出流程定义（包含BPMN文件和配置）
     * 
     * @param flowDefinitionIds 流程定义ID列表
     * @return 导出结果描述
     */
    Map<String, Object> exportDefinitions(List<Long> flowDefinitionIds);

    /**
     * 导入流程定义
     * 
     * @param importData 导入数据（JSON格式）
     * @return 导入结果
     */
    Map<String, Object> importDefinitions(String importData);

    /**
     * 迁移流程实例到新流程定义版本
     * 将进行中的流程实例迁移到新版本
     * 
     * @param sourceDefinitionId 源流程定义ID
     * @param targetDefinitionId 目标流程定义ID
     * @param migrateRunning 是否迁移进行中的实例
     * @return 迁移结果
     */
    Map<String, Object> migrateInstances(Long sourceDefinitionId, Long targetDefinitionId,
                                          boolean migrateRunning);

    /**
     * 检查流程定义兼容性
     * 
     * @param sourceDefinitionId 源定义ID
     * @param targetDefinitionId 目标定义ID
     * @return 兼容性报告
     */
    Map<String, Object> checkCompatibility(Long sourceDefinitionId, Long targetDefinitionId);

    /**
     * 批量更新流程分类
     * 
     * @param flowDefinitionIds 流程定义ID列表
     * @param newCategory 新分类
     * @return 更新数量
     */
    int batchUpdateCategory(List<Long> flowDefinitionIds, String newCategory);

    /**
     * 清理已完成的流程实例（归档）
     * 
     * @param beforeDays 清理多少天之前的已完成实例
     * @return 清理数量
     */
    int archiveCompletedInstances(int beforeDays);

    /**
     * 查询已归档实例
     * 
     * @param pageNum 页码
     * @param pageSize 每页数量
     * @param keyword 关键词
     * @return 归档实例列表和分页信息
     */
    Map<String, Object> listArchivedInstances(int pageNum, int pageSize, String keyword);

    /**
     * 恢复归档实例
     * 
     * @param instanceId 实例ID
     */
    void restoreArchivedInstance(Long instanceId);

    /**
     * 获取归档统计
     * 
     * @return 统计数据
     */
    Map<String, Object> getArchiveStats();
}
