package com.cqcnihao.bigx.flow.service;

import com.baomidou.mybatisplus.extension.repository.IRepository;
import com.cqcnihao.bigx.flow.entity.FlowUserFavorite;

import java.util.List;
import java.util.Map;

/**
 * 用户流程收藏服务接口
 * 
 * @author bigweb
 */
public interface FlowUserFavoriteService extends IRepository<FlowUserFavorite> {

    /**
     * 收藏流程
     * 
     * @param userId 用户ID
     * @param flowDefinitionId 流程定义ID
     */
    void addFavorite(String userId, Long flowDefinitionId);

    /**
     * 取消收藏
     * 
     * @param userId 用户ID
     * @param flowDefinitionId 流程定义ID
     */
    void removeFavorite(String userId, Long flowDefinitionId);

    /**
     * 查询我的收藏列表
     * 
     * @param userId 用户ID
     * @return 收藏的流程列表
     */
    List<Map<String, Object>> listMyFavorites(String userId);

    /**
     * 检查是否已收藏
     * 
     * @param userId 用户ID
     * @param flowDefinitionId 流程定义ID
     * @return 是否已收藏
     */
    boolean isFavorited(String userId, Long flowDefinitionId);

    /**
     * 获取推荐流程（基于收藏热度）
     * 
     * @param limit 返回数量
     * @return 推荐流程列表
     */
    List<Map<String, Object>> getRecommendations(int limit);
}
