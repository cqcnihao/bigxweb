package com.cqcnihao.bigx.flowjet.common;

import java.util.List;

/** 分页结果。 */
public record JetPageResult<T>(List<T> records, long total, int pageNum, int pageSize) {

    public static <T> JetPageResult<T> of(List<T> records, long total, int pageNum, int pageSize) {
        return new JetPageResult<>(records, total, pageNum, pageSize);
    }
}
