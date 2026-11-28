package com.cqcnihao.bigx.flow.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.repository.AbstractRepository;
import com.cqcnihao.bigx.core.exception.BusinessException;
import com.cqcnihao.bigx.flow.entity.FlowDefinition;
import com.cqcnihao.bigx.flow.entity.FlowUserFavorite;
import com.cqcnihao.bigx.flow.mapper.FlowUserFavoriteMapper;
import com.cqcnihao.bigx.flow.service.FlowDefinitionService;
import com.cqcnihao.bigx.flow.service.FlowUserFavoriteService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 用户流程收藏服务实现
 * 
 * @author bigweb
 */
@Slf4j
@Service
public class FlowUserFavoriteServiceImpl extends AbstractRepository<FlowUserFavoriteMapper, FlowUserFavorite> implements FlowUserFavoriteService {
    private final FlowUserFavoriteMapper baseMapper;

    public FlowUserFavoriteServiceImpl(FlowUserFavoriteMapper baseMapper) {
        this.baseMapper = baseMapper;
    }

    @Override
    public FlowUserFavoriteMapper getBaseMapper() {
        return baseMapper;
    }

    @Override
    public boolean saveBatch(java.util.Collection<FlowUserFavorite> entityList, int batchSize) {
        entityList.forEach(this::save);
        return true;
    }

    @Override
    public boolean saveOrUpdateBatch(java.util.Collection<FlowUserFavorite> entityList, int batchSize) {
        entityList.forEach(this::saveOrUpdate);
        return true;
    }

    @Override
    public boolean updateBatchById(java.util.Collection<FlowUserFavorite> entityList, int batchSize) {
        entityList.forEach(this::updateById);
        return true;
    }

    @Autowired
    private FlowDefinitionService flowDefinitionService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void addFavorite(String userId, Long flowDefinitionId) {
        // 检查流程是否存在
        FlowDefinition definition = flowDefinitionService.getById(flowDefinitionId);
        if (definition == null) {
            throw new BusinessException("404", "流程定义不存在: " + flowDefinitionId);
        }

        // 检查是否已收藏
        if (isFavorited(userId, flowDefinitionId)) {
            log.warn("流程已收藏: userId={}, flowDefinitionId={}", userId, flowDefinitionId);
            return;
        }

        // 创建收藏记录
        FlowUserFavorite favorite = new FlowUserFavorite();
        favorite.setUserId(userId);
        favorite.setFlowDefinitionId(flowDefinitionId);
        
        save(favorite);
        log.info("收藏流程成功: userId={}, flowDefinitionId={}", userId, flowDefinitionId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void removeFavorite(String userId, Long flowDefinitionId) {
        LambdaQueryWrapper<FlowUserFavorite> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FlowUserFavorite::getUserId, userId)
               .eq(FlowUserFavorite::getFlowDefinitionId, flowDefinitionId);
        
        remove(wrapper);
        log.info("取消收藏成功: userId={}, flowDefinitionId={}", userId, flowDefinitionId);
    }

    @Override
    public List<Map<String, Object>> listMyFavorites(String userId) {
        // 查询用户的收藏记录
        LambdaQueryWrapper<FlowUserFavorite> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FlowUserFavorite::getUserId, userId)
               .orderByDesc(FlowUserFavorite::getCreateTime);
        
        List<FlowUserFavorite> favorites = list(wrapper);

        // P1-1：收集流程定义ID后批量查询，避免 stream 中逐条 getById 造成 N+1
        List<Long> definitionIds = favorites.stream()
                .map(FlowUserFavorite::getFlowDefinitionId)
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());
        Map<Long, FlowDefinition> definitionMap = definitionIds.isEmpty()
                ? Collections.emptyMap()
                : flowDefinitionService.listByIds(definitionIds).stream()
                        .collect(Collectors.toMap(FlowDefinition::getId, d -> d));

        // 关联流程定义信息
        List<Map<String, Object>> result = favorites.stream().map(fav -> {
            FlowDefinition definition = definitionMap.get(fav.getFlowDefinitionId());
            Map<String, Object> map = new LinkedHashMap<>();
            
            if (definition != null) {
                map.put("favoriteId", fav.getId());
                map.put("flowDefinitionId", definition.getId());
                map.put("flowCode", definition.getFlowCode());
                map.put("flowName", definition.getFlowName());
                map.put("category", definition.getCategory());
                map.put("description", definition.getDescription());
                map.put("version", definition.getVersion());
                map.put("status", definition.getStatus());
                map.put("createTime", definition.getCreateTime());
                map.put("favoriteTime", fav.getCreateTime());
            }
            
            return map;
        }).filter(m -> !m.isEmpty()).collect(Collectors.toList());
        
        log.info("查询我的收藏: userId={}, count={}", userId, result.size());
        return result;
    }

    @Override
    public boolean isFavorited(String userId, Long flowDefinitionId) {
        LambdaQueryWrapper<FlowUserFavorite> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FlowUserFavorite::getUserId, userId)
               .eq(FlowUserFavorite::getFlowDefinitionId, flowDefinitionId);
        
        return count(wrapper) > 0;
    }

    @Override
    public List<Map<String, Object>> getRecommendations(int limit) {
        // 基于收藏热度推荐（收藏次数最多的流程）
        LambdaQueryWrapper<FlowUserFavorite> wrapper = new LambdaQueryWrapper<>();
        wrapper.select(FlowUserFavorite::getFlowDefinitionId)
               .groupBy(FlowUserFavorite::getFlowDefinitionId)
               .orderByDesc(FlowUserFavorite::getFlowDefinitionId);

        // S9：limit 做边界校验后走 MyBatis-Plus 分页参数，避免 SQL 片段拼接注入风险
        int safeLimit = Math.min(Math.max(limit, 1), 100);
        Page<FlowUserFavorite> page = page(new Page<>(1, safeLimit, false), wrapper);
        List<FlowUserFavorite> favorites = page.getRecords();

        // P1-1：批量查询流程定义，避免逐条 getById 造成 N+1
        List<Long> definitionIds = favorites.stream()
                .map(FlowUserFavorite::getFlowDefinitionId)
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());
        Map<Long, FlowDefinition> definitionMap = definitionIds.isEmpty()
                ? Collections.emptyMap()
                : flowDefinitionService.listByIds(definitionIds).stream()
                        .collect(Collectors.toMap(FlowDefinition::getId, d -> d));

        // 获取流程定义详情
        List<Map<String, Object>> recommendations = favorites.stream().map(fav -> {
            FlowDefinition definition = definitionMap.get(fav.getFlowDefinitionId());
            if (definition != null) {
                Map<String, Object> map = new LinkedHashMap<>();
                map.put("flowDefinitionId", definition.getId());
                map.put("flowCode", definition.getFlowCode());
                map.put("flowName", definition.getFlowName());
                map.put("category", definition.getCategory());
                map.put("description", definition.getDescription());
                map.put("version", definition.getVersion());
                return map;
            }
            return null;
        }).filter(Objects::nonNull).collect(Collectors.toList());
        
        log.info("获取推荐流程: count={}", recommendations.size());
        return recommendations;
    }
}