package com.cqcnihao.bigx.flowjet.client.kafka;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.TransactionAwareDataSourceProxy;

import javax.sql.DataSource;
import java.util.List;
import java.util.Map;

/** 死信落库；同一 (topic,partition,offset) 只记一条。 */
public class JetDeadLetterStore {

    private final JdbcTemplate jdbc;

    public JetDeadLetterStore(DataSource dataSource) {
        this.jdbc = new JdbcTemplate(new TransactionAwareDataSourceProxy(dataSource));
    }

    public int save(String topic, int partition, long offset, String key, String value) {
        return jdbc.update("INSERT IGNORE INTO jet_flow_dead_letter(original_topic,partition_id,offset_val,message_key,value) "
                        + "VALUES(?,?,?,?,?)", topic, partition, offset, key, value);
    }

    public List<Map<String, Object>> list(int limit) {
        int safe = Math.max(1, Math.min(limit, 500));
        return jdbc.queryForList("SELECT * FROM jet_flow_dead_letter ORDER BY create_time DESC LIMIT " + safe);
    }

    /** 重试成功后清理该 offset 的死信占位；返回受影响行数。 */
    public int delete(String topic, int partition, long offset) {
        return jdbc.update("DELETE FROM jet_flow_dead_letter WHERE original_topic=? AND partition_id=? AND offset_val=?",
                topic, partition, offset);
    }
}
