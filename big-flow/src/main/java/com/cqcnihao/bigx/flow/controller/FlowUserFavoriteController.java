package com.cqcnihao.bigx.flow.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.stp.StpUtil;
import com.cqcnihao.bigx.common.Result;
import com.cqcnihao.bigx.encrypt.annotation.SmEncrypt;
import com.cqcnihao.bigx.web.common.controller.BaseController;
import com.cqcnihao.bigx.flow.service.FlowUserFavoriteService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 用户流程收藏控制器
 * 
 * @author bigweb
 */
@Slf4j
@RestController
@RequestMapping("/flow/favorite")
@Tag(name = "流程收藏管理", description = "用户收藏流程的增删改查")
@SmEncrypt
@RequiredArgsConstructor
@SaCheckLogin
public class FlowUserFavoriteController extends BaseController {
    private final FlowUserFavoriteService favoriteService;

    /**
     * 收藏流程
     */
    @PostMapping("/add")
    @Operation(summary = "收藏流程", description = "将指定流程添加到我的收藏")
    public Result<Void> addFavorite(
            @Parameter(description = "流程定义ID") @RequestParam Long flowDefinitionId) {
        String userId = String.valueOf(StpUtil.getLoginIdDefaultNull());
        log.info("收藏流程: userId={}, flowDefinitionId={}", userId, flowDefinitionId);
        favoriteService.addFavorite(userId, flowDefinitionId);
        return Result.success();
    }

    /**
     * 取消收藏
     */
    @DeleteMapping("/remove")
    @Operation(summary = "取消收藏", description = "从我的收藏中移除指定流程")
    public Result<Void> removeFavorite(
            @Parameter(description = "流程定义ID") @RequestParam Long flowDefinitionId) {
        String userId = String.valueOf(StpUtil.getLoginIdDefaultNull());
        log.info("取消收藏: userId={}, flowDefinitionId={}", userId, flowDefinitionId);
        favoriteService.removeFavorite(userId, flowDefinitionId);
        return Result.success();
    }

    /**
     * 查询我的收藏列表
     */
    @GetMapping("/my-list")
    @Operation(summary = "查询我的收藏", description = "获取当前用户收藏的流程列表")
    public Result<List<Map<String, Object>>> listMyFavorites() {
        String userId = String.valueOf(StpUtil.getLoginIdDefaultNull());
        log.info("查询我的收藏: userId={}", userId);
        List<Map<String, Object>> favorites = favoriteService.listMyFavorites(userId);
        return Result.success(favorites);
    }

    /**
     * 检查是否已收藏
     */
    @GetMapping("/check")
    @Operation(summary = "检查收藏状态", description = "检查指定流程是否已收藏")
    public Result<Boolean> checkFavorite(
            @Parameter(description = "流程定义ID") @RequestParam Long flowDefinitionId) {
        String userId = String.valueOf(StpUtil.getLoginIdDefaultNull());
        boolean favorited = favoriteService.isFavorited(userId, flowDefinitionId);
        return Result.success(favorited);
    }

    /**
     * 获取推荐流程
     */
    @GetMapping("/recommend")
    @Operation(summary = "推荐流程", description = "基于收藏热度推荐流程")
    public Result<List<Map<String, Object>>> getRecommendations(
            @Parameter(description = "返回数量") @RequestParam(defaultValue = "10") int limit) {
        log.info("获取推荐流程: limit={}", limit);
        List<Map<String, Object>> recommendations = favoriteService.getRecommendations(limit);
        return Result.success(recommendations);
    }
}
