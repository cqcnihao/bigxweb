package com.cqcnihao.bigx.common.dto;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cqcnihao.bigx.common.util.PageUtil;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;

import java.io.Serializable;

/**
 * 统一分页上送 DTO。
 * <p>
 * 设计约束：
 * <ul>
 *   <li>GET 分页端点直接以 POJO 形式绑定 query 参数（Spring MVC setter 绑定），
 *       前端传参 <b>current / size / keyword</b> 保持不变，零改动迁移；</li>
 *   <li>页码/页大小经 {@link PageUtil} 同源钳制：current ≥ 1 且 ≤ {@value PageUtil#MAX_PAGE_NUM}，
 *       size ≥ 1 且 ≤ {@value PageUtil#MAX_PAGE_SIZE}，堵住大分页/深分页风险；</li>
 *   <li>keyword 为通用过滤字段（大多数列表接口的模糊查询入口），
 *       业务特有过滤条件仍以 @RequestParam(required=false) 形式并列。</li>
 * </ul>
 * 用法：
 * <pre>{@code
 * @GetMapping("/page")
 * public Result<IPage<UserVO>> page(PageDTO page, @RequestParam(required = false) String status) {
 *     return Result.ok(userService.page(page.safeCurrent(), page.safeSize(), status));
 * }
 * }</pre>
 */
@Data
public class PageDTO implements Serializable {

    /** 页码，从 1 开始，默认 1 */
    /** 当前页码，从 1 开始 */
    @Min(value =1, message ="页码必须大于等于 1")
    private long current = 1;

    /** 每页大小，默认 10 */
    @Min(value =1, message ="每页大小必须大于等于 1")
    @Max(value =100, message ="每页大小必须小于等于 100")
    private long size = 10;

    /** 通用关键字过滤（模糊匹配用户名/名称等，按各接口语义解释） */
    private String keyword;

    /** 排序字段，默认按创建时间降序 */
    private String sort;

    /** 排序方向，默认降序 */
    private String order = "desc";

    /** 是否需要分页，默认需要 */
    private Boolean needPaging =true;

    /** 钳制后的页码：≥1 且 ≤ MAX_PAGE_NUM（防深分页） */
    public long safeCurrent() {
        long c = current < 1 ? 1 : current;
        return Math.min(c, PageUtil.MAX_PAGE_NUM);
    }

    /** 钳制后的每页大小：≥1 且 ≤ MAX_PAGE_SIZE（防大分页拖库） */
    public long safeSize() {
        long s = size < 1 ? PageUtil.DEFAULT_PAGE_SIZE : size;
        return Math.min(s, PageUtil.MAX_PAGE_SIZE);
    }

    /** 是否携带有效关键字 */
    public boolean hasKeyword() {
        return keyword != null && !keyword.isBlank();
    }

    /** 转 MyBatis-Plus 分页对象（已钳制） */
    public <T> Page<T> toPage() {
        return new Page<>(safeCurrent(), safeSize());
    }
}
