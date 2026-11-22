package com.cqcnihao.bigx.flow.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.repository.AbstractRepository;
import com.cqcnihao.bigx.core.exception.BusinessException;
import com.cqcnihao.bigx.flow.entity.FlowCategory;
import com.cqcnihao.bigx.flow.mapper.FlowCategoryMapper;
import com.cqcnihao.bigx.flow.service.FlowCategoryService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 流程分类服务实现
 * 
 * @author bigweb
 */
@Slf4j
@Service
public class FlowCategoryServiceImpl extends AbstractRepository<FlowCategoryMapper, FlowCategory>
        implements FlowCategoryService {
    private final FlowCategoryMapper baseMapper;

    public FlowCategoryServiceImpl(FlowCategoryMapper baseMapper) {
        this.baseMapper = baseMapper;
    }

    @Override
    public FlowCategoryMapper getBaseMapper() {
        return baseMapper;
    }

    @Override
    public boolean saveBatch(java.util.Collection<FlowCategory> entityList, int batchSize) {
        entityList.forEach(this::save);
        return true;
    }

    @Override
    public boolean saveOrUpdateBatch(java.util.Collection<FlowCategory> entityList, int batchSize) {
        entityList.forEach(this::saveOrUpdate);
        return true;
    }

    @Override
    public boolean updateBatchById(java.util.Collection<FlowCategory> entityList, int batchSize) {
        entityList.forEach(this::updateById);
        return true;
    }

    @Override
    @Cacheable(cacheNames = "flowCategory:listEnabled")
    public List<FlowCategory> listEnabled() {
        LambdaQueryWrapper<FlowCategory> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FlowCategory::getStatus, 1)
                .orderByAsc(FlowCategory::getSort);
        return list(wrapper);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(cacheNames = "flowCategory:listEnabled", allEntries = true)
    public FlowCategory createCategory(FlowCategory category) {
        // 检查编码唯一性
        LambdaQueryWrapper<FlowCategory> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FlowCategory::getCategoryCode, category.getCategoryCode());
        if (count(wrapper) > 0) {
            throw new BusinessException("409", "分类编码已存在: " + category.getCategoryCode());
        }

        category.setStatus(1);
        category.setDeleted(0);
        save(category);

        log.info("创建流程分类成功: id={}, code={}", category.getId(), category.getCategoryCode());
        return category;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(cacheNames = "flowCategory:listEnabled", allEntries = true)
    public FlowCategory updateCategory(FlowCategory category) {
        FlowCategory existing = getById(category.getId());
        if (existing == null) {
            throw new BusinessException("404", "分类不存在");
        }

        // 如果修改了编码，检查唯一性
        if (category.getCategoryCode() != null &&
                !category.getCategoryCode().equals(existing.getCategoryCode())) {
            LambdaQueryWrapper<FlowCategory> wrapper = new LambdaQueryWrapper<>();
            wrapper.eq(FlowCategory::getCategoryCode, category.getCategoryCode());
            if (count(wrapper) > 0) {
                throw new BusinessException("409", "分类编码已存在: " + category.getCategoryCode());
            }
        }

        updateById(category);
        log.info("更新流程分类成功: id={}", category.getId());
        return getById(category.getId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(cacheNames = "flowCategory:listEnabled", allEntries = true)
    public void deleteCategory(Long id) {
        FlowCategory existing = getById(id);
        if (existing == null) {
            throw new BusinessException("404", "分类不存在");
        }
        removeById(id);
        log.info("删除流程分类成功: id={}", id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(cacheNames = "flowCategory:listEnabled", allEntries = true)
    public void updateStatus(Long id, Integer status) {
        FlowCategory existing = getById(id);
        if (existing == null) {
            throw new BusinessException("404", "分类不存在");
        }
        existing.setStatus(status);
        updateById(existing);
        log.info("更新分类状态成功: id={}, status={}", id, status);
    }
}