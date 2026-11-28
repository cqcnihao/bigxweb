package com.cqcnihao.bigx.common.util;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.metadata.OrderItem;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Collections;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 分页工具类
 * 提供多种分页查询方式，优化深分页性能
 */
@Data
@NoArgsConstructor
public class PageUtil {
    
    /**
     * 默认分页大小
     */
    public static final int DEFAULT_PAGE_SIZE = 10;
    
    /**
     * 最大分页大小
     */
    public static final int MAX_PAGE_SIZE = 100;
    
    /**
     * 最大页数（防止深度分页）
     */
    public static final int MAX_PAGE_NUM = 1000;
    
    /**
     * 创建MyBatis-Plus分页对象
     * 
     * @param current 页码（从1开始）
     * @param size 每页大小
     * @param <T> 实体类型
     * @return 分页对象
     */
    public static <T> Page<T> createPage(Integer current, Integer size) {
        int currentPage = (current == null || current < 1) ? 1 : current;
        int pageSize = (size == null || size < 1) ? DEFAULT_PAGE_SIZE : size;
        
        // 限制最大页码
        if (currentPage > MAX_PAGE_NUM) {
            currentPage = MAX_PAGE_NUM;
        }
        
        // 限制最大页大小
        if (pageSize > MAX_PAGE_SIZE) {
            pageSize = MAX_PAGE_SIZE;
        }

        return new Page<>(currentPage, pageSize);
    }
    
    /**
     * 创建MyBatis-Plus分页对象（带排序）
     * 
     * @param current 页码
     * @param size 每页大小
     * @param orderField 排序字段
     * @param isAsc 是否升序
     * @param <T> 实体类型
     * @return 分页对象
     */
    public static <T> Page<T> createPage(Integer current, Integer size, 
                                         String orderField, boolean isAsc) {
        Page<T> page = createPage(current, size);
        
        if (StrUtil.isNotBlank(orderField)) {
            if (isAsc) {
                page.addOrder(OrderItem.asc(StrUtil.toCamelCase(orderField)
                ));
            } else {
                page.addOrder(OrderItem.desc(StrUtil.toCamelCase(orderField)
                ));
            }
        }
        
        return page;
    }
    
    /**
     * 转换分页结果
     * 
     * @param sourcePage 源分页
     * @param converter 转换器
     * @param <S> 源类型
     * @param <T> 目标类型
     * @return 转换后的分页
     */
    public static <S, T> PageResult<T> convert(Page<S> sourcePage, Function<S, T> converter) {
        List<T> records = sourcePage.getRecords().stream()
            .map(converter)
            .collect(Collectors.toList());
        
        PageResult<T> result = new PageResult<>();
        result.setList(records);
        result.setTotal(sourcePage.getTotal());
        result.setCurrent((int) sourcePage.getCurrent());
        result.setSize((int) sourcePage.getSize());
        result.setPages((int) sourcePage.getPages());
        
        return result;
    }
    
    /**
     * 构建分页结果
     * 
     * @param page MyBatis-Plus分页对象
     * @param <T> 实体类型
     * @return 分页结果
     */
    public static <T> PageResult<T> buildResult(Page<T> page) {
        PageResult<T> result = new PageResult<>();
        result.setList(page.getRecords());
        result.setTotal(page.getTotal());
        result.setCurrent((int) page.getCurrent());
        result.setSize((int) page.getSize());
        result.setPages((int) page.getPages());
        
        return result;
    }
    
    /**
     * 构建空的分页结果
     * 
     * @param current 页码
     * @param size 每页大小
     * @param <T> 实体类型
     * @return 空分页结果
     */
    public static <T> PageResult<T> emptyResult(int current, int size) {
        PageResult<T> result = new PageResult<>();
        result.setList(Collections.emptyList());
        result.setTotal(0L);
        result.setCurrent(current);
        result.setSize(size);
        result.setPages(0);
        
        return result;
    }
    
    /**
     * 计算偏移量
     * 
     * @param current 页码（从1开始）
     * @param size 每页大小
     * @return 偏移量
     */
    public static int calculateOffset(int current, int size) {
        return (current - 1) * size;
    }
    
    /**
     * 验证分页参数
     * 
     * @param current 页码
     * @param size 每页大小
     * @return 是否合法
     */
    public static boolean isValid(int current, int size) {
        return current > 0 && size > 0 && current <= MAX_PAGE_NUM && size <= MAX_PAGE_SIZE;
    }
    
    /**
     * 分页结果封装
     * 
     * @param <T> 实体类型
     */
    @Data
    public static class PageResult<T> {
        /**
         * 数据列表
         */
        private List<T> list;
        
        /**
         * 总记录数
         */
        private Long total;
        
        /**
         * 当前页码
         */
        private Integer current;
        
        /**
         * 每页大小
         */
        private Integer size;
        
        /**
         * 总页数
         */
        private Integer pages;
        
        /**
         * 是否有下一页
         */
        public boolean hasNext() {
            return current < pages;
        }
        
        /**
         * 是否有上一页
         */
        public boolean hasPrevious() {
            return current > 1;
        }
        
        /**
         * 是否为空
         */
        public boolean isEmpty() {
            return list == null || list.isEmpty();
        }
    }
}
