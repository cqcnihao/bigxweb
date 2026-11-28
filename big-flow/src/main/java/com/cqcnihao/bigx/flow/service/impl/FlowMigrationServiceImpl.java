package com.cqcnihao.bigx.flow.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.cqcnihao.bigx.core.exception.BusinessException;
import com.cqcnihao.bigx.flow.entity.FlowDefinition;
import com.cqcnihao.bigx.flow.entity.FlowInstance;
import com.cqcnihao.bigx.flow.entity.FlowVersion;
import com.cqcnihao.bigx.flow.mapper.FlowInstanceMapper;
import com.cqcnihao.bigx.flow.service.FlowDefinitionService;
import com.cqcnihao.bigx.flow.service.FlowInstanceService;
import com.cqcnihao.bigx.flow.service.FlowMigrationService;
import com.cqcnihao.bigx.flow.service.FlowVersionService;
import tools.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 流程迁移工具服务实现
 * 
 * @author bigweb
 */
@Slf4j
@Service
public class FlowMigrationServiceImpl implements FlowMigrationService {

    @Autowired
    private FlowDefinitionService flowDefinitionService;

    @Autowired
    private FlowInstanceService flowInstanceService;

    @Autowired
    private FlowVersionService flowVersionService;

    @Autowired
    private FlowInstanceMapper flowInstanceMapper;

    @Autowired
    private ObjectMapper objectMapper;

    @Override
    public Map<String, Object> exportDefinitions(List<Long> flowDefinitionIds) {
        Map<String, Object> result = new LinkedHashMap<>();
        List<Map<String, Object>> definitions = new ArrayList<>();

        for (Long id : flowDefinitionIds) {
            FlowDefinition def = flowDefinitionService.getById(id);
            if (def == null) {
                log.warn("导出跳过: 流程定义不存在 id={}", id);
                continue;
            }

            Map<String, Object> defData = new LinkedHashMap<>();
            defData.put("id", def.getId());
            defData.put("flowCode", def.getFlowCode());
            defData.put("flowName", def.getFlowName());
            defData.put("category", def.getCategory());
            defData.put("description", def.getDescription());
            defData.put("version", def.getVersion());
            defData.put("status", def.getStatus());
            defData.put("bpmnFilePath", def.getBpmnFilePath());
            defData.put("createTime", def.getCreateTime());

            // 导出关联的版本记录
            List<FlowVersion> versions = flowVersionService.listVersions(id);
            List<Map<String, Object>> versionData = versions.stream().map(v -> {
                Map<String, Object> vMap = new LinkedHashMap<>();
                vMap.put("versionNo", v.getVersionNo());
                vMap.put("description", v.getDescription());
                vMap.put("bpmnFilePath", v.getBpmnFilePath());
                vMap.put("publishTime", v.getPublishTime());
                vMap.put("publishByName", v.getPublishByName());
                return vMap;
            }).collect(Collectors.toList());
            defData.put("versions", versionData);

            definitions.add(defData);
        }

        result.put("exportTime", LocalDateTime.now().toString());
        result.put("count", definitions.size());
        result.put("definitions", definitions);

        log.info("导出流程定义成功: count={}", definitions.size());
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> importDefinitions(String importData) {
        Map<String, Object> result = new LinkedHashMap<>();
        int successCount = 0;
        int skipCount = 0;
        List<String> errors = new ArrayList<>();

        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> data = objectMapper.readValue(importData, Map.class);
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> definitions = (List<Map<String, Object>>) data.get("definitions");

            if (definitions == null || definitions.isEmpty()) {
                throw new BusinessException("400", "导入数据为空");
            }

            for (Map<String, Object> defMap : definitions) {
                try {
                    String flowCode = (String) defMap.get("flowCode");

                    // 检查是否已存在
                    LambdaQueryWrapper<FlowDefinition> wrapper = new LambdaQueryWrapper<>();
                    wrapper.eq(FlowDefinition::getFlowCode, flowCode);
                    if (flowDefinitionService.count(wrapper) > 0) {
                        skipCount++;
                        errors.add("跳过已存在: " + flowCode);
                        continue;
                    }

                    FlowDefinition def = new FlowDefinition();
                    def.setFlowCode(flowCode);
                    def.setFlowName((String) defMap.get("flowName"));
                    def.setCategory((String) defMap.get("category"));
                    def.setDescription((String) defMap.get("description"));
                    def.setStatus(0); // 导入为草稿
                    def.setVersion(1);
                    def.setDeleted(0);
                    flowDefinitionService.save(def);
                    successCount++;

                } catch (Exception e) {
                    errors.add("导入失败: " + e.getMessage());
                }
            }

        } catch (Exception e) {
            // S11：内部异常细节只进日志，客户端返回固定业务文案
            log.error("解析导入数据失败", e);
            throw new BusinessException("500", "解析导入数据失败，请稍后重试");
        }

        result.put("successCount", successCount);
        result.put("skipCount", skipCount);
        result.put("errors", errors);

        log.info("导入流程定义完成: success={}, skip={}, errors={}", successCount, skipCount, errors.size());
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> migrateInstances(Long sourceDefinitionId, Long targetDefinitionId,
                                                 boolean migrateRunning) {
        Map<String, Object> result = new LinkedHashMap<>();

        FlowDefinition source = flowDefinitionService.getById(sourceDefinitionId);
        FlowDefinition target = flowDefinitionService.getById(targetDefinitionId);

        if (source == null || target == null) {
            throw new BusinessException("404", "源或目标流程定义不存在");
        }
        if (target.getStatus() != 1) {
            throw new BusinessException("400", "目标流程定义未发布，无法迁移");
        }

        // 查询需要迁移的实例
        LambdaQueryWrapper<FlowInstance> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FlowInstance::getFlowDefinitionId, sourceDefinitionId);
        if (!migrateRunning) {
            // 仅迁移进行中的实例（已完成的无需迁移）
            wrapper.eq(FlowInstance::getStatus, 1);
        }
        List<FlowInstance> instances = flowInstanceService.list(wrapper);

        int migratedCount = 0;
        List<String> errors = new ArrayList<>();

        for (FlowInstance instance : instances) {
            try {
                // 更新实例的流程定义ID（简化迁移，实际生产环境需要更复杂的处理）
                instance.setFlowDefinitionId(targetDefinitionId);
                flowInstanceService.updateById(instance);
                migratedCount++;
            } catch (Exception e) {
                errors.add("实例ID=" + instance.getId() + " 迁移失败: " + e.getMessage());
            }
        }

        result.put("totalInstances", instances.size());
        result.put("migratedCount", migratedCount);
        result.put("errors", errors);

        log.info("迁移流程实例完成: source={}, target={}, migrated={}",
                sourceDefinitionId, targetDefinitionId, migratedCount);
        return result;
    }

    @Override
    public Map<String, Object> checkCompatibility(Long sourceDefinitionId, Long targetDefinitionId) {
        Map<String, Object> result = new LinkedHashMap<>();

        FlowDefinition source = flowDefinitionService.getById(sourceDefinitionId);
        FlowDefinition target = flowDefinitionService.getById(targetDefinitionId);

        if (source == null || target == null) {
            throw new BusinessException("404", "源或目标流程定义不存在");
        }

        boolean compatible = true;
        List<String> issues = new ArrayList<>();

        // 检查分类是否一致
        if (!Objects.equals(source.getCategory(), target.getCategory())) {
            issues.add("流程分类不同: " + source.getCategory() + " vs " + target.getCategory());
        }

        // 检查目标是否已发布
        if (target.getStatus() != 1) {
            compatible = false;
            issues.add("目标流程定义未发布");
        }

        // 检查BPMN文件
        if (Objects.equals(source.getBpmnFilePath(), target.getBpmnFilePath())) {
            issues.add("BPMN文件路径相同，可能为同一版本");
        }

        // 统计进行中的实例数
        long runningInstances = flowInstanceService.count(
                new LambdaQueryWrapper<FlowInstance>()
                        .eq(FlowInstance::getFlowDefinitionId, sourceDefinitionId)
                        .eq(FlowInstance::getStatus, 1));

        result.put("compatible", compatible);
        result.put("issues", issues);
        result.put("sourceDefinition", Map.of(
                "id", source.getId(),
                "flowName", source.getFlowName(),
                "version", source.getVersion()
        ));
        result.put("targetDefinition", Map.of(
                "id", target.getId(),
                "flowName", target.getFlowName(),
                "version", target.getVersion()
        ));
        result.put("runningInstancesToMigrate", runningInstances);

        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int batchUpdateCategory(List<Long> flowDefinitionIds, String newCategory) {
        LambdaUpdateWrapper<FlowDefinition> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(FlowDefinition::getId, flowDefinitionIds)
                .set(FlowDefinition::getCategory, newCategory);
        int count = flowDefinitionService.update(wrapper) ? flowDefinitionIds.size() : 0;
        log.info("批量更新分类成功: count={}, category={}", count, newCategory);
        return count;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int archiveCompletedInstances(int beforeDays) {
        LocalDateTime cutoffDate = LocalDateTime.now().minusDays(beforeDays);

        // 使用批量 UPDATE 替代逐条查询+逐条更新
        LambdaUpdateWrapper<FlowInstance> updateWrapper = new LambdaUpdateWrapper<>();
        updateWrapper.eq(FlowInstance::getStatus, 0) // 已完成
                .lt(FlowInstance::getEndTime, cutoffDate)
                .eq(FlowInstance::getArchived, 0) // 仅归档未归档的
                .set(FlowInstance::getArchived, 1);

        int count = flowInstanceMapper.update(null, updateWrapper);
        log.info("归档已完成流程实例: count={}, beforeDays={}", count, beforeDays);
        return count;
    }

    @Override
    public Map<String, Object> listArchivedInstances(int current, int size, String keyword) {
        Map<String, Object> result = new LinkedHashMap<>();
        
        // 查询已归档的实例（archived=1）
        LambdaQueryWrapper<FlowInstance> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FlowInstance::getArchived, 1);
        
        if (keyword != null && !keyword.isEmpty()) {
            wrapper.and(w -> w.like(FlowInstance::getTitle, keyword)
                    .or()
                    .like(FlowInstance::getStartUserName, keyword));
        }
        
        wrapper.orderByDesc(FlowInstance::getEndTime);
        
        // 分页查询
        com.baomidou.mybatisplus.extension.plugins.pagination.Page<FlowInstance> page = 
            new com.baomidou.mybatisplus.extension.plugins.pagination.Page<>(current, size);
        com.baomidou.mybatisplus.core.metadata.IPage<FlowInstance> pageResult = 
            flowInstanceMapper.selectPage(page, wrapper);
        
        result.put("total", pageResult.getTotal());
        result.put("current", current);
        result.put("size", size);
        result.put("pages", pageResult.getPages());
        result.put("records", pageResult.getRecords());
        
        log.info("查询已归档实例: total={}", pageResult.getTotal());
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void restoreArchivedInstance(Long instanceId) {
        FlowInstance instance = flowInstanceMapper.selectById(instanceId);
        if (instance == null) {
            throw new BusinessException("404", "实例不存在: " + instanceId);
        }
        
        if (instance.getArchived() == null || instance.getArchived() == 0) {
            throw new BusinessException("500", "实例未归档，无需恢复: " + instanceId);
        }
        
        // 恢复实例（设置 archived=0）
        LambdaUpdateWrapper<FlowInstance> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FlowInstance::getId, instanceId)
               .set(FlowInstance::getArchived, 0);
        
        flowInstanceMapper.update(null, wrapper);
        log.info("恢复归档实例成功: instanceId={}", instanceId);
    }

    @Override
    public Map<String, Object> getArchiveStats() {
        Map<String, Object> stats = new LinkedHashMap<>();
        
        // 统计已归档数量
        LambdaQueryWrapper<FlowInstance> archivedWrapper = new LambdaQueryWrapper<>();
        archivedWrapper.eq(FlowInstance::getArchived, 1);
        long archivedCount = flowInstanceMapper.selectCount(archivedWrapper);
        
        // 统计活跃实例数量
        LambdaQueryWrapper<FlowInstance> activeWrapper = new LambdaQueryWrapper<>();
        activeWrapper.eq(FlowInstance::getArchived, 0);
        long activeCount = flowInstanceMapper.selectCount(activeWrapper);
        
        // 按状态统计
        LambdaQueryWrapper<FlowInstance> runningWrapper = new LambdaQueryWrapper<>();
        runningWrapper.eq(FlowInstance::getArchived, 0)
                     .eq(FlowInstance::getStatus, 1);
        long runningCount = flowInstanceMapper.selectCount(runningWrapper);
        
        LambdaQueryWrapper<FlowInstance> completedWrapper = new LambdaQueryWrapper<>();
        completedWrapper.eq(FlowInstance::getArchived, 0)
                       .eq(FlowInstance::getStatus, 0);
        long completedCount = flowInstanceMapper.selectCount(completedWrapper);
        
        stats.put("archivedCount", archivedCount);
        stats.put("activeCount", activeCount);
        stats.put("runningCount", runningCount);
        stats.put("completedCount", completedCount);
        
        log.info("查询归档统计: archived={}, active={}", archivedCount, activeCount);
        return stats;
    }
}
