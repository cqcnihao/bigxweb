package com.cqcnihao.bigx.flow.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.repository.AbstractRepository;
import com.cqcnihao.bigx.core.exception.BusinessException;
import com.cqcnihao.bigx.flow.entity.FlowFormDefinition;
import com.cqcnihao.bigx.flow.mapper.FlowFormDefinitionMapper;
import com.cqcnihao.bigx.flow.service.FlowFormDefinitionService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 流程表单设计器服务实现
 * 
 * @author bigweb
 */
@Slf4j
@Service
public class FlowFormDefinitionServiceImpl extends AbstractRepository<FlowFormDefinitionMapper, FlowFormDefinition>
        implements FlowFormDefinitionService {
    private final FlowFormDefinitionMapper baseMapper;

    public FlowFormDefinitionServiceImpl(FlowFormDefinitionMapper baseMapper) {
        this.baseMapper = baseMapper;
    }

    @Override
    public FlowFormDefinitionMapper getBaseMapper() {
        return baseMapper;
    }

    @Override
    public boolean saveBatch(java.util.Collection<FlowFormDefinition> entityList, int batchSize) {
        entityList.forEach(this::save);
        return true;
    }

    @Override
    public boolean saveOrUpdateBatch(java.util.Collection<FlowFormDefinition> entityList, int batchSize) {
        entityList.forEach(this::saveOrUpdate);
        return true;
    }

    @Override
    public boolean updateBatchById(java.util.Collection<FlowFormDefinition> entityList, int batchSize) {
        entityList.forEach(this::updateById);
        return true;
    }

    /** 分页查询上限 */
    private static final int MAX_PAGE_SIZE = 200;

    @Override
    public List<FlowFormDefinition> listForms(String formName, Integer status) {
        LambdaQueryWrapper<FlowFormDefinition> wrapper = buildFormQueryWrapper(formName, status);
        return list(wrapper);
    }

    @Override
    public IPage<FlowFormDefinition> pageForms(int pageNum, int pageSize, String formName, Integer status) {
        pageSize = Math.min(pageSize, MAX_PAGE_SIZE);
        LambdaQueryWrapper<FlowFormDefinition> wrapper = buildFormQueryWrapper(formName, status);
        return page(new Page<>(pageNum, pageSize), wrapper);
    }

    private LambdaQueryWrapper<FlowFormDefinition> buildFormQueryWrapper(String formName, Integer status) {
        LambdaQueryWrapper<FlowFormDefinition> wrapper = new LambdaQueryWrapper<>();
        if (formName != null && !formName.isEmpty()) {
            wrapper.like(FlowFormDefinition::getFormName, formName);
        }
        if (status != null) {
            wrapper.eq(FlowFormDefinition::getStatus, status);
        }
        wrapper.orderByDesc(FlowFormDefinition::getCreateTime);
        return wrapper;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public FlowFormDefinition createForm(FlowFormDefinition form) {
        // 检查编码唯一
        LambdaQueryWrapper<FlowFormDefinition> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FlowFormDefinition::getFormCode, form.getFormCode());
        if (count(wrapper) > 0) {
            throw new BusinessException("409", "表单编码已存在: " + form.getFormCode());
        }

        form.setStatus(0); // 草稿
        form.setVersion(1);
        form.setDeleted(0);
        save(form);

        log.info("创建表单成功: id={}, formCode={}", form.getId(), form.getFormCode());
        return form;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public FlowFormDefinition updateForm(FlowFormDefinition form) {
        FlowFormDefinition existing = getById(form.getId());
        if (existing == null) {
            throw new BusinessException("404", "表单不存在");
        }
        if (existing.getStatus() == 1) {
            throw new BusinessException("400", "已发布的表单不能直接修改，请先创建新版本");
        }

        updateById(form);
        log.info("更新表单成功: id={}", form.getId());
        return getById(form.getId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void publishForm(Long id) {
        FlowFormDefinition form = getById(id);
        if (form == null) {
            throw new BusinessException("404", "表单不存在");
        }
        if (form.getFormSchema() == null || form.getFormSchema().isEmpty()) {
            throw new BusinessException("400", "表单Schema不能为空");
        }

        form.setStatus(1); // 已发布
        updateById(form);
        log.info("发布表单成功: id={}", id);
    }

    @Override
    public FlowFormDefinition getByFlowDefinitionId(Long flowDefinitionId) {
        LambdaQueryWrapper<FlowFormDefinition> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FlowFormDefinition::getFlowDefinitionId, flowDefinitionId)
                .eq(FlowFormDefinition::getStatus, 1)
                .orderByDesc(FlowFormDefinition::getVersion)
                .last("LIMIT 1");
        return getOne(wrapper);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteForm(Long id) {
        FlowFormDefinition form = getById(id);
        if (form == null) {
            throw new BusinessException("404", "表单不存在");
        }
        if (form.getStatus() == 1) {
            throw new BusinessException("400", "已发布的表单不能删除，请先停用");
        }
        removeById(id);
        log.info("删除表单成功: id={}", id);
    }
}