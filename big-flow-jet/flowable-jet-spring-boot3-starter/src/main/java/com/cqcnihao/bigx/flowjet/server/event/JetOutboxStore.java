package com.cqcnihao.bigx.flowjet.server.event;

import com.cqcnihao.bigx.flowjet.server.support.JetJdbcHelper;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 本地消息表：业务动作与事件落库共用调用方事务（JdbcHelper 已事务包装）。
 * 投递成功/失败/死信状态全部可查询、可补偿。
 */
public class JetOutboxStore {

    public record OutboxRow(long id, String eventId, String payload, String targetUrl, int attempts) {}

    private final JetJdbcHelper db;
    private final ObjectMapper objectMapper;

    public JetOutboxStore(JetJdbcHelper db, ObjectMapper objectMapper) {
        this.db = db;
        this.objectMapper = objectMapper;
    }

    /** 与业务动作同一事务内调用；eventId 唯一，重入（INSERT IGNORE）不产生第二条也不抛异常。 */
    public void publish(ApprovalStatusEvent event, String targetUrl) {
        try {
            db.update("INSERT IGNORE INTO jet_event_outbox(event_id,event_type,payload,target_url,status,attempts,next_retry_at) "
                            + "VALUES(?,?,?,?,'PENDING',0,NOW())",
                    event.eventId(), event.eventType(), objectMapper.writeValueAsString(event), targetUrl);
        } catch (Exception e) {
            throw new IllegalStateException("事件落库失败，业务动作应回滚", e);
        }
    }

    private static final long CLAIM_TIMEOUT_MILLIS = 60_000L;

    /** 领取待投递事件：逐条原子更新为 CLAIMING，避免多实例重复投递同一事件。 */
    public List<OutboxRow> poll(int limit) {
        // 进程崩溃后遗留的领取记录超时回收；正常投递会由 success/failed/dead 改写状态
        db.update("UPDATE jet_event_outbox SET status='PENDING',updated_at=NOW() "
                        + "WHERE status='CLAIMING' AND updated_at<?",
                new java.sql.Timestamp(System.currentTimeMillis() - CLAIM_TIMEOUT_MILLIS));
        List<Map<String, Object>> candidates = db.query(
                "SELECT id,event_id,payload,target_url,attempts FROM jet_event_outbox "
                        + "WHERE status IN ('PENDING','FAILED') AND next_retry_at <= NOW() "
                        + "ORDER BY created_at LIMIT " + clamp(limit));
        List<OutboxRow> claimed = new ArrayList<>();
        for (Map<String, Object> r : candidates) {
            long id = ((Number) r.get("id")).longValue();
            int affected = db.update("UPDATE jet_event_outbox SET status='CLAIMING',updated_at=NOW() "
                    + "WHERE id=? AND status IN ('PENDING','FAILED')", id);
            if (affected > 0) {
                claimed.add(new OutboxRow(id,
                        String.valueOf(r.get("event_id")),
                        String.valueOf(r.get("payload")),
                        r.get("target_url") == null ? null : String.valueOf(r.get("target_url")),
                        ((Number) r.get("attempts")).intValue()));
            }
        }
        return claimed;
    }

    /** 无可用投递目标时释放已领取事件，避免等待超时回收。 */
    public int release(long id) {
        return db.update("UPDATE jet_event_outbox SET status='PENDING',updated_at=NOW() "
                + "WHERE id=? AND status='CLAIMING'", id);
    }

    public void success(long id) {
        db.update("UPDATE jet_event_outbox SET status='SENT',last_error=NULL,updated_at=NOW() WHERE id=?", id);
    }

    public void failed(long id, int attempts, long nextRetryAt, String error) {
        db.update("UPDATE jet_event_outbox SET status='FAILED',attempts=?,next_retry_at=?,last_error=?,updated_at=NOW() WHERE id=?",
                attempts, new java.sql.Timestamp(nextRetryAt), truncate(error), id);
    }

    public void dead(long id, int attempts, String error) {
        db.update("UPDATE jet_event_outbox SET status='DEAD',attempts=?,last_error=?,updated_at=NOW() WHERE id=?",
                attempts, truncate(error), id);
    }

    /** 人工补偿：仅失败/死信事件可重置为可投递，attempts 归零。 */
    public int retry(long id) {
        return db.update("UPDATE jet_event_outbox SET status='PENDING',attempts=0,next_retry_at=NOW(),"
                + "last_error=NULL,updated_at=NOW() WHERE id=? AND status IN ('FAILED','DEAD')", id);
    }

    public List<Map<String, Object>> deadLetters(int limit) {
        return db.query("SELECT id,event_id,event_type,payload,target_url,status,attempts,last_error,"
                + "created_at,updated_at FROM jet_event_outbox "
                + "WHERE status='DEAD' ORDER BY created_at DESC LIMIT " + clamp(limit));
    }

    public List<Map<String, Object>> list(String status, int limit) {
        if (status == null || status.isBlank()) {
            return db.query("SELECT id,event_id,event_type,payload,target_url,status,attempts,last_error,"
                    + "created_at,updated_at FROM jet_event_outbox "
                    + "ORDER BY created_at DESC LIMIT " + clamp(limit));
        }
        return db.query("SELECT id,event_id,event_type,payload,target_url,status,attempts,last_error,"
                + "created_at,updated_at FROM jet_event_outbox "
                + "WHERE status=? ORDER BY created_at DESC LIMIT " + clamp(limit), status);
    }

    /** LIMIT 必须是正整数：0/负数直接拼进 SQL 会语法错误。 */
    private static int clamp(int limit) {
        return Math.max(1, Math.min(limit, 500));
    }

    private static String truncate(String value) {
        if (value == null) {
            return null;
        }
        return value.length() > 1000 ? value.substring(0, 1000) : value;
    }
}
