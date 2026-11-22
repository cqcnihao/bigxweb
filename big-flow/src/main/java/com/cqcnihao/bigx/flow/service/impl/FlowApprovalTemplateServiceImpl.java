package com.cqcnihao.bigx.flow.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.repository.AbstractRepository;
import com.cqcnihao.bigx.core.exception.BusinessException;
import com.cqcnihao.bigx.flow.entity.FlowApprovalTemplate;
import com.cqcnihao.bigx.flow.mapper.FlowApprovalTemplateMapper;
import com.cqcnihao.bigx.flow.service.FlowApprovalTemplateService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 审批意见模板服务实现
 *
 * @author bigweb
 */
@Slf4j
@Service
public class FlowApprovalTemplateServiceImpl
        extends AbstractRepository<FlowApprovalTemplateMapper, FlowApprovalTemplate>
        implements FlowApprovalTemplateService {
    private final FlowApprovalTemplateMapper baseMapper;

    public FlowApprovalTemplateServiceImpl(FlowApprovalTemplateMapper baseMapper) {
        this.baseMapper = baseMapper;
    }

    @Override
    public FlowApprovalTemplateMapper getBaseMapper() {
        return baseMapper;
    }

    @Override
    public boolean saveBatch(java.util.Collection<FlowApprovalTemplate> entityList, int batchSize) {
        entityList.forEach(this::save);
        return true;
    }

    @Override
    public boolean saveOrUpdateBatch(java.util.Collection<FlowApprovalTemplate> entityList, int batchSize) {
        entityList.forEach(this::saveOrUpdate);
        return true;
    }

    @Override
    public boolean updateBatchById(java.util.Collection<FlowApprovalTemplate> entityList, int batchSize) {
        entityList.forEach(this::updateById);
        return true;
    }

    private static final int MAX_PAGE_SIZE = 200;

    @Override
    public IPage<FlowApprovalTemplate> pageTemplates(int pageNum, int pageSize, String templateName, String category) {
        pageSize = Math.min(pageSize, MAX_PAGE_SIZE);
        LambdaQueryWrapper<FlowApprovalTemplate> wrapper = new LambdaQueryWrapper<>();
        if (templateName != null && !templateName.isBlank()) {
            wrapper.like(FlowApprovalTemplate::getTemplateName, templateName);
        }
        if (category != null && !category.isBlank()) {
            wrapper.eq(FlowApprovalTemplate::getCategory, category);
        }
        wrapper.orderByAsc(FlowApprovalTemplate::getSortOrder)
                .orderByDesc(FlowApprovalTemplate::getCreateTime);
        return page(new Page<>(pageNum, pageSize), wrapper);
    }

    @Override
    public List<FlowApprovalTemplate> listByCategory(String category, String taskKey) {
        LambdaQueryWrapper<FlowApprovalTemplate> wrapper = new LambdaQueryWrapper<>();
        if (category != null && !category.isBlank()) {
            wrapper.eq(FlowApprovalTemplate::getCategory, category);
        }
        if (taskKey != null && !taskKey.isBlank()) {
            wrapper.and(w -> w.eq(FlowApprovalTemplate::getTaskKey, taskKey)
                    .or().isNull(FlowApprovalTemplate::getTaskKey)
                    .or().eq(FlowApprovalTemplate::getTaskKey, ""));
        }
        wrapper.orderByAsc(FlowApprovalTemplate::getSortOrder)
                .orderByDesc(FlowApprovalTemplate::getCreateTime);
        return list(wrapper);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public FlowApprovalTemplate createTemplate(FlowApprovalTemplate template) {
        if (template.getTemplateName() == null || template.getTemplateName().isBlank()) {
            throw new BusinessException("400", "模板名称不能为空");
        }
        if (template.getContent() == null || template.getContent().isBlank()) {
            throw new BusinessException("400", "模板内容不能为空");
        }
        template.setDeleted(0);
        if (template.getSortOrder() == null) {
            template.setSortOrder(0);
        }
        save(template);
        log.info("创建审批意见模板成功: id={}, name={}", template.getId(), template.getTemplateName());
        return template;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public FlowApprovalTemplate updateTemplate(FlowApprovalTemplate template) {
        FlowApprovalTemplate existing = getById(template.getId());
        if (existing == null) {
            throw new BusinessException("404", "模板不存在");
        }
        updateById(template);
        log.info("更新审批意见模板成功: id={}", template.getId());
        return getById(template.getId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteTemplate(Long id) {
        FlowApprovalTemplate existing = getById(id);
        if (existing == null) {
            throw new BusinessException("404", "模板不存在");
        }
        removeById(id);
        log.info("删除审批意见模板成功: id={}", id);
    }
}