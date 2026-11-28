package com.cqcnihao.bigx.flow.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.repository.AbstractRepository;
import com.cqcnihao.bigx.core.exception.BusinessException;
import com.cqcnihao.bigx.flow.entity.FlowDefinition;
import com.cqcnihao.bigx.flow.entity.FlowVersion;
import com.cqcnihao.bigx.flow.mapper.FlowVersionMapper;
import com.cqcnihao.bigx.flow.service.FlowDefinitionService;
import com.cqcnihao.bigx.flow.service.FlowVersionService;
import com.cqcnihao.bigx.flow.service.DistributedLockService;
import lombok.extern.slf4j.Slf4j;
import org.flowable.engine.RepositoryService;
import org.flowable.engine.repository.Deployment;
import org.flowable.engine.repository.ProcessDefinition;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

/**
 * 流程版本管理服务实现
 * 
 * @author bigweb
 */
@Slf4j
@Service
public class FlowVersionServiceImpl extends AbstractRepository<FlowVersionMapper, FlowVersion>
        implements FlowVersionService {
    private final FlowVersionMapper baseMapper;

    public FlowVersionServiceImpl(FlowVersionMapper baseMapper) {
        this.baseMapper = baseMapper;
    }

    @Override
    public FlowVersionMapper getBaseMapper() {
        return baseMapper;
    }

    @Override
    public boolean saveBatch(java.util.Collection<FlowVersion> entityList, int batchSize) {
        entityList.forEach(this::save);
        return true;
    }

    @Override
    public boolean saveOrUpdateBatch(java.util.Collection<FlowVersion> entityList, int batchSize) {
        entityList.forEach(this::saveOrUpdate);
        return true;
    }

    @Override
    public boolean updateBatchById(java.util.Collection<FlowVersion> entityList, int batchSize) {
        entityList.forEach(this::updateById);
        return true;
    }

    @Autowired
    private FlowDefinitionService flowDefinitionService;

    @Autowired
    private RepositoryService repositoryService;

    @Autowired
    private DistributedLockService distributedLockService;

    @Override
    public List<FlowVersion> listVersions(Long flowDefinitionId) {
        LambdaQueryWrapper<FlowVersion> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FlowVersion::getFlowDefinitionId, flowDefinitionId)
                .orderByDesc(FlowVersion::getVersionNo);
        return list(wrapper);
    }

    @Override
    public FlowVersion getActiveVersion(Long flowDefinitionId) {
        LambdaQueryWrapper<FlowVersion> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FlowVersion::getFlowDefinitionId, flowDefinitionId)
                .eq(FlowVersion::getActive, true)
                .last("LIMIT 1");
        return getOne(wrapper);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public FlowVersion publishVersion(Long flowDefinitionId, String description,
                                       Long publishBy, String publishByName) {
        // 分布式锁防止并发发布重复版本号
        return distributedLockService.executeWithLock("version:" + flowDefinitionId, () ->
                doPublishVersion(flowDefinitionId, description, publishBy, publishByName));
    }

    /**
     * 实际发布版本逻辑（已在分布式锁保护下执行）
     */
    private FlowVersion doPublishVersion(Long flowDefinitionId, String description,
                                          Long publishBy, String publishByName) {
        FlowDefinition definition = flowDefinitionService.getById(flowDefinitionId);
        if (definition == null) {
            throw new BusinessException("404", "流程定义不存在");
        }
        if (definition.getBpmnFilePath() == null || definition.getBpmnFilePath().isEmpty()) {
            throw new BusinessException("400", "请先上传BPMN文件");
        }

        // 获取当前最大版本号
        List<FlowVersion> versions = listVersions(flowDefinitionId);
        int nextVersionNo = versions.isEmpty() ? 1 : versions.get(0).getVersionNo() + 1;

        // 取消当前激活版本
        LambdaUpdateWrapper<FlowVersion> updateWrapper = new LambdaUpdateWrapper<>();
        updateWrapper.eq(FlowVersion::getFlowDefinitionId, flowDefinitionId)
                .eq(FlowVersion::getActive, true)
                .set(FlowVersion::getActive, false);
        update(updateWrapper);

        try {
            // 部署新版本到Flowable
            Deployment deployment;
            Path bpmnFile = Paths.get(definition.getBpmnFilePath());
            if (Files.exists(bpmnFile)) {
                // 从文件系统部署（配置化存储路径）
                try (InputStream is = Files.newInputStream(bpmnFile)) {
                    deployment = repositoryService.createDeployment()
                            .name(definition.getFlowName() + " v" + nextVersionNo)
                            .category(definition.getCategory())
                            .addInputStream(bpmnFile.getFileName().toString(), is)
                            .deploy();
                }
            } else {
                // 兼容旧版 classpath 资源
                deployment = repositoryService.createDeployment()
                        .name(definition.getFlowName() + " v" + nextVersionNo)
                        .category(definition.getCategory())
                        .addClasspathResource(definition.getBpmnFilePath())
                        .deploy();
            }

            ProcessDefinition processDefinition = repositoryService.createProcessDefinitionQuery()
                    .deploymentId(deployment.getId())
                    .singleResult();

            // 创建版本记录
            FlowVersion version = new FlowVersion()
                    .setFlowDefinitionId(flowDefinitionId)
                    .setVersionNo(nextVersionNo)
                    .setDescription(description)
                    .setProcessDefinitionId(processDefinition.getId())
                    .setBpmnFilePath(definition.getBpmnFilePath())
                    .setActive(true)
                    .setPublishBy(publishBy)
                    .setPublishByName(publishByName)
                    .setPublishTime(LocalDateTime.now());
            save(version);

            // 更新流程定义
            definition.setProcessDefinitionId(processDefinition.getId())
                    .setProcessDefinitionKey(processDefinition.getKey())
                    .setVersion(nextVersionNo)
                    .setStatus(1); // 已发布
            flowDefinitionService.updateById(definition);

            log.info("发布新版本成功: flowDefinitionId={}, versionNo={}", flowDefinitionId, nextVersionNo);
            return version;

        } catch (Exception e) {
            log.error("发布版本失败: flowDefinitionId={}", flowDefinitionId, e);
            // S11：内部异常细节只进日志，客户端返回固定业务文案
            throw new BusinessException("500", "发布版本失败，请稍后重试");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void rollbackToVersion(Long versionId, Long operateBy, String operateByName) {
        FlowVersion targetVersion = getById(versionId);
        if (targetVersion == null) {
            throw new BusinessException("404", "版本不存在");
        }

        FlowDefinition definition = flowDefinitionService.getById(targetVersion.getFlowDefinitionId());
        if (definition == null) {
            throw new BusinessException("404", "流程定义不存在");
        }

        // 取消当前激活版本
        LambdaUpdateWrapper<FlowVersion> updateWrapper = new LambdaUpdateWrapper<>();
        updateWrapper.eq(FlowVersion::getFlowDefinitionId, definition.getId())
                .eq(FlowVersion::getActive, true)
                .set(FlowVersion::getActive, false);
        update(updateWrapper);

        // 激活目标版本
        targetVersion.setActive(true);
        updateById(targetVersion);

        // 更新流程定义
        definition.setProcessDefinitionId(targetVersion.getProcessDefinitionId())
                .setBpmnFilePath(targetVersion.getBpmnFilePath())
                .setVersion(targetVersion.getVersionNo());
        flowDefinitionService.updateById(definition);

        log.info("回滚版本成功: flowDefinitionId={}, rollbackToVersion={}",
                definition.getId(), targetVersion.getVersionNo());
    }

    @Override
    public String compareVersions(Long versionId1, Long versionId2) {
        FlowVersion version1 = getById(versionId1);
        FlowVersion version2 = getById(versionId2);

        if (version1 == null || version2 == null) {
            throw new BusinessException("404", "版本不存在");
        }

        StringBuilder diff = new StringBuilder();
        diff.append("版本比较报告\n");
        diff.append("==============================\n");
        diff.append(String.format("版本1: v%d (ID: %d)\n", version1.getVersionNo(), versionId1));
        diff.append(String.format("  - 流程定义ID: %s\n", version1.getProcessDefinitionId()));
        diff.append(String.format("  - BPMN文件: %s\n", version1.getBpmnFilePath()));
        diff.append(String.format("  - 发布时间: %s\n", version1.getPublishTime()));
        diff.append(String.format("  - 发布人: %s\n", version1.getPublishByName()));
        diff.append(String.format("  - 描述: %s\n", version1.getDescription()));
        diff.append("\n");
        diff.append(String.format("版本2: v%d (ID: %d)\n", version2.getVersionNo(), versionId2));
        diff.append(String.format("  - 流程定义ID: %s\n", version2.getProcessDefinitionId()));
        diff.append(String.format("  - BPMN文件: %s\n", version2.getBpmnFilePath()));
        diff.append(String.format("  - 发布时间: %s\n", version2.getPublishTime()));
        diff.append(String.format("  - 发布人: %s\n", version2.getPublishByName()));
        diff.append(String.format("  - 描述: %s\n", version2.getDescription()));
        diff.append("\n");

        // 差异分析
        diff.append("差异分析:\n");
        if (!version1.getProcessDefinitionId().equals(version2.getProcessDefinitionId())) {
            diff.append("  - 流程定义ID不同\n");
        }
        if (!version1.getBpmnFilePath().equals(version2.getBpmnFilePath())) {
            diff.append("  - BPMN文件路径不同\n");
        }
        if (Objects.equals(version1.getBpmnFilePath(), version2.getBpmnFilePath()) &&
                Objects.equals(version1.getProcessDefinitionId(), version2.getProcessDefinitionId())) {
            diff.append("  - BPMN文件相同，仅为重新部署\n");
        }

        return diff.toString();
    }
}