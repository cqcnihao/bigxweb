package com.cqcnihao.bigx.flowjet.server.support;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.TransactionAwareDataSourceProxy;

import javax.sql.DataSource;
import java.util.List;
import java.util.Map;

/**
 * 事务友好的 JDBC 入口。
 * <p>
 * 用 {@link TransactionAwareDataSourceProxy} 包装数据源：调用方加 {@code @Transactional}
 * 时读写自动参与同一事务；不加则各自提交。业务动作与 outbox 插入因此天然原子。
 */
public class JetJdbcHelper {

    private final JdbcTemplate jdbcTemplate;

    public JetJdbcHelper(DataSource dataSource) {
        this.jdbcTemplate = new JdbcTemplate(new TransactionAwareDataSourceProxy(dataSource));
    }

    public JdbcTemplate jdbc() {
        return jdbcTemplate;
    }

    public int update(String sql, Object... args) {
        return jdbcTemplate.update(sql, args);
    }

    public List<Map<String, Object>> query(String sql, Object... args) {
        return jdbcTemplate.queryForList(sql, args);
    }
}
