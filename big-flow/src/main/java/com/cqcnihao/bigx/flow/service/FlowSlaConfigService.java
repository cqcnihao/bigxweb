package com.cqcnihao.bigx.flow.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.repository.IRepository;
import com.cqcnihao.bigx.flow.entity.FlowSlaConfig;

import java.util.List;

/**
 * 流程 SLA 配置服务接口
 *
 * @author bigweb
 */
public interface FlowSlaConfigService extends IRepository<FlowSlaConfig> {

    /**
     * 分页查询 SLA 配置
     *
     * @param pageNum          页码
     * @param pageSize         每页大小
     * @param flowDefinitionId 流程定义ID
     * @param enabled          是否启用
     * @return 分页结果
     */
    IPage<FlowSlaConfig> pageConfigs(int pageNum, int pageSize, Long flowDefinitionId, Integer enabled);

    /**
     * 查询指定流程定义的全部 SLA 配置
     *
     * @param flowDefinitionId 流程定义ID
     * @return SLA 配置列表
     */
    List<FlowSlaConfig> listByDefinitionId(Long flowDefinitionId);

    /**
     * 创建 SLA 配置
     *
     * @param config SLA 配置
     * @return SLA 配置
     */
    FlowSlaConfig createConfig(FlowSlaConfig config);

    /**
     * 更新 SLA 配置
     *
     * @param config SLA 配置
     * @return SLA 配置
     */
    FlowSlaConfig updateConfig(FlowSlaConfig config);

    /**
     * 删除 SLA 配置
     *
     * @param id SLA 配置ID
     */
    void deleteConfig(Long id);

    /**
     * 切换启用/禁用
     *
     * @param id      SLA 配置ID
     * @param enabled 1-启用，0-禁用
     */
    void toggleEnabled(Long id, Integer enabled);

    /**
     * 执行 SLA 检查并触发告警（由定时任务调用）
     *
     * @return 本次告警数量
     */
    int checkAndAlert();
}
