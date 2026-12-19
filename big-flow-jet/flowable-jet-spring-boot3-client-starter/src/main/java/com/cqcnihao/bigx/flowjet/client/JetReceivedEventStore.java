package com.cqcnihao.bigx.flowjet.client;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.TransactionAwareDataSourceProxy;

import javax.sql.DataSource;

/** 消费端幂等去重：event_id 唯一键；处理失败删除占位以便服务端重投。 */
public class JetReceivedEventStore {

    private final JdbcTemplate jdbcTemplate;

    public JetReceivedEventStore(DataSource dataSource) {
        this.jdbcTemplate = new JdbcTemplate(new TransactionAwareDataSourceProxy(dataSource));
    }

    /** true = 首次接收；false = 重复事件。 */
    public boolean tryInsert(String eventId, String eventType) {
        try {
            return jdbcTemplate.update("INSERT INTO jet_event_received(event_id,event_type) VALUES(?,?)",
                    eventId, eventType) == 1;
        } catch (org.springframework.dao.DuplicateKeyException e) {
            return false;
        }
    }

    public void remove(String eventId) {
        jdbcTemplate.update("DELETE FROM jet_event_received WHERE event_id=?", eventId);
    }

    public int count() {
        Integer count = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM jet_event_received", Integer.class);
        return count == null ? 0 : count;
    }
}
