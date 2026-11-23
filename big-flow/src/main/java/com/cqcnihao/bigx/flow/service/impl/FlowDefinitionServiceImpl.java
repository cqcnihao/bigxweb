package com.cqcnihao.bigx.flow.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.repository.AbstractRepository;
import com.cqcnihao.bigx.core.exception.BusinessException;
import com.cqcnihao.bigx.flow.entity.FlowDefinition;
import com.cqcnihao.bigx.flow.mapper.FlowDefinitionMapper;
import com.cqcnihao.bigx.flow.service.FlowDefinitionService;
import lombok.extern.slf4j.Slf4j;
import org.flowable.engine.RepositoryService;
import org.flowable.engine.repository.Deployment;
import org.flowable.engine.repository.ProcessDefinition;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.zip.ZipInputStream;

/**
 * 流程定义服务实现
 * 
 * @author bigweb
 */
@Slf4j
@Service
public class FlowDefinitionServiceImpl extends AbstractRepository<FlowDefinitionMapper, FlowDefinition> 
        implements FlowDefinitionService {
    private final FlowDefinitionMapper baseMapper;

    public FlowDefinitionServiceImpl(FlowDefinitionMapper baseMapper) {
        this.baseMapper = baseMapper;
    }

    @Override
    public FlowDefinitionMapper getBaseMapper() {
        return baseMapper;
    }

    @Override
    public boolean saveBatch(java.util.Collection<FlowDefinition> entityList, int batchSize) {
        entityList.forEach(this::save);
        return true;
    }

    @Override
    public boolean saveOrUpdateBatch(java.util.Collection<FlowDefinition> entityList, int batchSize) {
        entityList.forEach(this::saveOrUpdate);
        return true;
    }

    @Override
    public boolean updateBatchById(java.util.Collection<FlowDefinition> entityList, int batchSize) {
        entityList.forEach(this::updateById);
        return true;
    }

    @Autowired
    private RepositoryService repositoryService;

    @Value("${flow.storage.bpmn-path:./data/flow/bpmn}")
    private String bpmnStoragePath;

    @Override
    public List<FlowDefinition> list(String flowName, String category, Integer status) {
        LambdaQueryWrapper<FlowDefinition> wrapper = buildQueryWrapper(flowName, category, status);
        return list(wrapper);
    }

    /** 分页查询上限 */
    private static final int MAX_PAGE_SIZE = 200;

    @Override
    public IPage<FlowDefinition> page(int pageNum, int pageSize, String flowName, String category, Integer status) {
        pageSize = Math.min(pageSize, MAX_PAGE_SIZE);
        LambdaQueryWrapper<FlowDefinition> wrapper = buildQueryWrapper(flowName, category, status);
        return page(new Page<>(pageNum, pageSize), wrapper);
    }

    /**
     * 构建查询条件
     */
    private LambdaQueryWrapper<FlowDefinition> buildQueryWrapper(String flowName, String category, Integer status) {
        LambdaQueryWrapper<FlowDefinition> wrapper = new LambdaQueryWrapper<>();
        if (flowName != null && !flowName.isEmpty()) {
            wrapper.like(FlowDefinition::getFlowName, flowName);
        }
        if (category != null && !category.isEmpty()) {
            wrapper.eq(FlowDefinition::getCategory, category);
        }
        if (status != null) {
            wrapper.eq(FlowDefinition::getStatus, status);
        }
        wrapper.orderByDesc(FlowDefinition::getCreateTime);
        return wrapper;
    }

    @Override
    @Cacheable(cacheNames = "flowDefinition", key = "#id")
    public FlowDefinition getById(Serializable id) {
        return super.getById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public FlowDefinition create(FlowDefinition definition) {
        if (definition == null) {
            throw new BusinessException("400", "流程定义不能为空");
        }
        if (definition.getFlowCode() == null || definition.getFlowCode().isBlank()) {
            throw new BusinessException("400", "流程编码不能为空");
        }
        if (definition.getFlowName() == null || definition.getFlowName().isBlank()) {
            throw new BusinessException("400", "流程名称不能为空");
        }

        LambdaQueryWrapper<FlowDefinition> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FlowDefinition::getFlowCode, definition.getFlowCode());
        long count = count(wrapper);
        if (count > 0) {
            throw new BusinessException("409", "流程编码已存在: " + definition.getFlowCode());
        }
        
        definition.setStatus(0);
        definition.setVersion(1);
        definition.setDeleted(0);
        
        save(definition);
        
        log.info("创建流程定义成功: id={}, flowCode={}", definition.getId(), definition.getFlowCode());
        return definition;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(cacheNames = "flowDefinition", key = "#definition.id")
    public FlowDefinition update(FlowDefinition definition) {
        if (definition == null || definition.getId() == null) {
            throw new BusinessException("400", "流程定义ID不能为空");
        }

        FlowDefinition existing = getById(definition.getId());
        if (existing == null) {
            throw new BusinessException("404", "流程定义不存在");
        }
        
        updateById(definition);
        
        log.info("更新流程定义成功: id={}", definition.getId());
        return getById(definition.getId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(cacheNames = "flowDefinition", key = "#id")
    public void delete(Long id) {
        FlowDefinition definition = getById(id);
        if (definition == null) {
            throw new BusinessException("404", "流程定义不存在");
        }
        
        // 如果已发布，需要先停用
        if (definition.getStatus() == 1) {
            throw new BusinessException("400", "已发布的流程定义需要先停用");
        }
        
        // 逻辑删除
        removeById(id);
        
        log.info("删除流程定义成功: id={}", id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int batchDelete(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        // 检查是否全部可删除（非已发布状态）
        List<FlowDefinition> definitions = listByIds(ids);
        List<Long> publishedIds = definitions.stream()
                .filter(d -> d.getStatus() != null && d.getStatus() == 1)
                .map(FlowDefinition::getId)
                .toList();
        if (!publishedIds.isEmpty()) {
            throw new BusinessException("500", "已发布的流程定义需要先停用，ID: " + publishedIds);
        }
        int count = 0;
        for (Long id : ids) {
            if (removeById(id)) {
                count++;
            }
        }
        log.info("批量删除流程定义成功: total={}, deleted={}", ids.size(), count);
        return count;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(cacheNames = "flowDefinition", key = "#id")
    public void publish(Long id) {
        FlowDefinition definition = getById(id);
        if (definition == null) {
            throw new BusinessException("404", "流程定义不存在");
        }
        
        if (definition.getBpmnFilePath() == null || definition.getBpmnFilePath().isEmpty()) {
            throw new BusinessException("400", "请先上传BPMN文件");
        }
        
        try {
            // 部署流程定义到Flowable
            Path bpmnFile = Paths.get(definition.getBpmnFilePath());
            Deployment deployment;
            if (Files.exists(bpmnFile)) {
                // 从文件系统部署（配置化存储路径）
                try (InputStream is = Files.newInputStream(bpmnFile)) {
                    deployment = repositoryService.createDeployment()
                            .name(definition.getFlowName())
                            .category(definition.getCategory())
                            .addInputStream(bpmnFile.getFileName().toString(), is)
                            .deploy();
                }
            } else {
                // 兑容旧版 classpath 资源
                deployment = repositoryService.createDeployment()
                        .name(definition.getFlowName())
                        .category(definition.getCategory())
                        .addClasspathResource(definition.getBpmnFilePath())
                        .deploy();
            }
            
            // 查询部署的流程定义
            ProcessDefinition processDefinition = repositoryService.createProcessDefinitionQuery()
                    .deploymentId(deployment.getId())
                    .singleResult();
            
            // 更新流程定义信息
            definition.setProcessDefinitionId(processDefinition.getId());
            definition.setProcessDefinitionKey(processDefinition.getKey());
            definition.setStatus(1); // 已发布
            
            updateById(definition);
            
            log.info("发布流程定义成功: id={}, processDefinitionId={}", id, processDefinition.getId());
            
        } catch (Exception e) {
            log.error("发布流程定义失败: id={}", id, e);
            throw new BusinessException("500", "发布流程定义失败: " + e.getMessage());
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(cacheNames = "flowDefinition", key = "#id")
    public void suspend(Long id) {
        FlowDefinition definition = getById(id);
        if (definition == null) {
            throw new BusinessException("404", "流程定义不存在");
        }
        
        if (definition.getStatus() != 1) {
            throw new BusinessException("400", "只有已发布的流程定义可以停用");
        }
        
        try {
            // 停用Flowable流程定义
            repositoryService.suspendProcessDefinitionByKey(definition.getProcessDefinitionKey());
            
            // 更新状态
            definition.setStatus(2); // 已停用
            updateById(definition);
            
            log.info("停用流程定义成功: id={}", id);
            
        } catch (Exception e) {
            log.error("停用流程定义失败: id={}", id, e);
            throw new BusinessException("500", "停用流程定义失败: " + e.getMessage());
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(cacheNames = "flowDefinition", key = "#id")
    public void resume(Long id) {
        FlowDefinition definition = getById(id);
        if (definition == null) {
            throw new BusinessException("404", "流程定义不存在");
        }

        if (definition.getStatus() != 2) {
            throw new BusinessException("400", "只有已停用的流程定义可以恢复");
        }

        try {
            // 重新激活Flowable流程定义
            repositoryService.activateProcessDefinitionByKey(definition.getProcessDefinitionKey());

            // 更新状态
            definition.setStatus(1); // 已发布
            updateById(definition);

            log.info("恢复流程定义成功: id={}", id);

        } catch (Exception e) {
            log.error("恢复流程定义失败: id={}", id, e);
            throw new BusinessException("500", "恢复流程定义失败: " + e.getMessage());
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String uploadBpmnFile(MultipartFile file) {
        if (file.isEmpty()) {
            throw new BusinessException("400", "文件不能为空");
        }

        String fileName = file.getOriginalFilename();
        if (fileName == null || (!fileName.endsWith(".bpmn20.xml") && !fileName.endsWith(".bpmn"))) {
            throw new BusinessException("400", "只支持BPMN文件格式");
        }

        try {
            // 确定保存目录：使用配置化的存储路径
            Path processesDir = Paths.get(bpmnStoragePath);
            Files.createDirectories(processesDir);

            // 如果同名文件已存在，添加时间戳避免覆盖
            Path targetPath = processesDir.resolve(fileName);
            if (Files.exists(targetPath)) {
                String baseName = fileName.substring(0, fileName.lastIndexOf('.'));
                String ext = fileName.substring(fileName.lastIndexOf('.'));
                if (baseName.endsWith(".bpmn20")) {
                    baseName = baseName.substring(0, baseName.lastIndexOf('.'));
                    ext = ".bpmn20" + ext;
                }
                fileName = baseName + "_" + System.currentTimeMillis() + ext;
                targetPath = processesDir.resolve(fileName);
            }

            // 保存文件
            file.transferTo(targetPath.toFile());

            // 返回文件系统绝对路径（publish 时优先从文件系统加载）
            String filePath = targetPath.toAbsolutePath().toString();
            log.info("上传BPMN文件成功: {}", targetPath);
            return filePath;

        } catch (IOException e) {
            log.error("上传BPMN文件失败", e);
            throw new BusinessException("500", "上传文件失败: " + e.getMessage());
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public FlowDefinition clone(Long sourceId, String newFlowName, String newFlowCode) {
        FlowDefinition source = getById(sourceId);
        if (source == null) {
            throw new BusinessException("404", "源流程定义不存在");
        }
        // 检查新编码唯一性
        LambdaQueryWrapper<FlowDefinition> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FlowDefinition::getFlowCode, newFlowCode);
        if (count(wrapper) > 0) {
            throw new BusinessException("409", "流程编码已存在: " + newFlowCode);
        }

        FlowDefinition cloned = new FlowDefinition();
        cloned.setFlowName(newFlowName);
        cloned.setFlowCode(newFlowCode);
        cloned.setCategory(source.getCategory());
        cloned.setDescription("克隆自: " + source.getFlowName() + " (" + source.getFlowCode() + ")");
        cloned.setBpmnFilePath(source.getBpmnFilePath());
        cloned.setStatus(0); // 草稿
        cloned.setVersion(1);
        cloned.setDeleted(0);
        save(cloned);

        log.info("克隆流程定义成功: sourceId={}, newId={}, newFlowCode={}", sourceId, cloned.getId(), newFlowCode);
        return cloned;
    }

    @Override
    public byte[] getDeployedBpmnXml(Long definitionId) {
        FlowDefinition definition = getById(definitionId);
        if (definition == null || definition.getProcessDefinitionId() == null) {
            return null;
        }

        try {
            // 从 Flowable 引擎获取已部署的资源
            ProcessDefinition processDefinition = repositoryService.createProcessDefinitionQuery()
                    .processDefinitionId(definition.getProcessDefinitionId())
                    .singleResult();
            if (processDefinition == null) {
                return null;
            }

            String resourceName = processDefinition.getResourceName();
            try (InputStream is = repositoryService.getResourceAsStream(
                    processDefinition.getDeploymentId(), resourceName)) {
                if (is == null) {
                    return null;
                }
                return is.readAllBytes();
            }
        } catch (Exception e) {
            log.error("获取已部署BPMN XML失败: definitionId={}", definitionId, e);
            return null;
        }
    }
}