package com.cqcnihao.bigx.flowjet.common.db;

import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.TransactionAwareDataSourceProxy;

import javax.sql.DataSource;
import java.util.List;
import java.util.Map;

/**
 * 极简 JDBC 封装。数据源用 TransactionAwareDataSourceProxy 包装：
 * 调用方加 @Transactional 自动参与，不加则各自提交。
 */
public class JdbcHelper {

    private final JdbcTemplate jdbc;

    public JdbcHelper(DataSource dataSource) {
        this.jdbc = new JdbcTemplate(new TransactionAwareDataSourceProxy(dataSource));
    }

    public int update(String sql, Object... args) {
        return jdbc.update(sql, args);
    }

    public long count(String sql, Object... args) {
        Long value = jdbc.queryForObject(sql, Long.class, args);
        return value == null ? 0L : value;
    }

    public <T> T selectOne(String sql, Class<T> type, Object... args) {
        try {
            return jdbc.queryForObject(sql, type, args);
        } catch (EmptyResultDataAccessException e) {
            return null;
        }
    }

    public Map<String, Object> selectOne(String sql, Object... args) {
        List<Map<String, Object>> rows = selectList(sql, args);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public List<Map<String, Object>> selectList(String sql, Object... args) {
        return jdbc.queryForList(sql, args);
    }

    public List<Map<String, Object>> selectPage(String sql, int pageNum, int pageSize, Object... args) {
        int safePage = Math.max(1, pageNum);
        int safeSize = Math.min(200, Math.max(1, pageSize));
        // 用 long 计算偏移量，避免 pageNum 很大时 int 溢出成负数导致 SQL 报错
        long offset = (long) (safePage - 1) * safeSize;
        return jdbc.queryForList(sql + " LIMIT " + safeSize + " OFFSET " + offset, args);
    }
}
