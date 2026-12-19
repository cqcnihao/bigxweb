package com.cqcnihao.bigx.flowjet.core.db;

import com.cqcnihao.bigx.flowjet.common.FlowUser;
import com.cqcnihao.bigx.flowjet.common.FlowUserContext;
import com.cqcnihao.bigx.flowjet.common.JetBizException;
import com.cqcnihao.bigx.flowjet.common.db.JdbcHelper;
import org.springframework.dao.DuplicateKeyException;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 纯 JDBC 业务数据访问：模型/表单/分组/绑定/业务单/关系人/消息表。
 * <p>
 * 多租户：tenant_id 列在 6 张业务表（process_model/form/group/business_binding/process_business/flow_cc）上。
 * 读：`tenant_id = ? OR tenant_id IS NULL`（存量 NULL 行对所有租户可见，不迁移）；
 * 写：优先用上下文当前用户的 tenantId。未开启或取不到身份时不过滤（保持旧行为）。
 */
public class JetBizDao {

    private static final int VERSION_RETRY_ATTEMPTS = 20;

    private final JdbcHelper db;

    /** 是否启用多租户过滤；由自动配置按 flowable-jet.tenant-enabled 注入。 */
    private boolean tenantEnabled = true;

    public JetBizDao(JdbcHelper db) { this.db = db; }

    public void setTenantEnabled(boolean tenantEnabled) { this.tenantEnabled = tenantEnabled; }

    /** 当前租户：未开启或无身份时返回 null（不过滤）。 */
    private String currentTenantId() {
        if (!tenantEnabled) {
            return null;
        }
        FlowUser user = FlowUserContext.get();
        String tenantId = user == null ? null : user.getTenantId();
        return tenantId == null || tenantId.isBlank() ? null : tenantId;
    }

    /** 租户过滤片段 + 参数；NULL 行对所有租户可见。 */
    private String tenantClause() {
        return currentTenantId() == null ? "" : " AND (tenant_id = ? OR tenant_id IS NULL)";
    }

    private void addTenantArg(List<Object> args) {
        String tenantId = currentTenantId();
        if (tenantId != null) {
            args.add(tenantId);
        }
    }

    private static Object[] toArray(List<Object> args) {
        return args.toArray();
    }

    // ---------- 模型 / 表单 / 版本 ----------
    public int createModel(String modelKey, String name, String category, String groupCode,
                           String processDefKey, String createBy, String bpmnXml) {
        List<Object> args = new ArrayList<>();
        args.add(modelKey);
        args.add(name);
        // /def/create 只有 category，没有 groupCode；listModels(category) 按 group_code 过滤，
        // 不能把 category 塞进 form_json（随后 create_form 会覆盖），否则模型列表按分类永远查不到。
        args.add(groupCode == null || groupCode.isBlank() ? category : groupCode);
        args.add(null);
        args.add(bpmnXml);
        args.add(createBy);
        String tenantId = currentTenantId();
        args.add(tenantId);
        try {
            return db.update("INSERT INTO jet_process_model(model_key,name,group_code,form_json,bpmn_xml,version,status,created_by,tenant_id) "
                            + "VALUES(?,?,?,?,?,1,'DRAFT',?,?)",
                    toArray(args));
        } catch (DuplicateKeyException e) {
            throw new JetBizException(-1, "模型编码已存在: " + modelKey);
        }
    }

    public Map<String, Object> getModel(String modelId) {
        List<Object> args = new ArrayList<>();
        args.add(modelId);
        addTenantArg(args);
        return db.selectOne("SELECT * FROM jet_process_model WHERE id=?" + tenantClause(), toArray(args));
    }

    public Map<String, Object> selectModelByKey(String modelKey) {
        List<Object> args = new ArrayList<>();
        args.add(modelKey);
        addTenantArg(args);
        return db.selectOne("SELECT * FROM jet_process_model WHERE model_key=?" + tenantClause()
                + " ORDER BY version DESC LIMIT 1", toArray(args));
    }

    public List<Map<String, Object>> listDeployedModels() {
        List<Object> args = new ArrayList<>();
        args.addAll(List.of());
        addTenantArg(args);
        return db.selectList("SELECT * FROM jet_process_model WHERE status='DEPLOYED'" + tenantClause()
                + " ORDER BY updated_at DESC LIMIT 200", toArray(args));
    }

    public int markDeployed(String modelId) {
        return db.update("UPDATE jet_process_model SET status='DEPLOYED' WHERE id=?", modelId);
    }

    /** 部署新版本时把同 key 的其他版本回退为草稿，避免多个 DEPLOYED 同时出现在可发起列表。 */
    public int markDraftByModelKeyExcept(String modelKey, String modelId) {
        List<Object> args = new ArrayList<>();
        args.add(modelKey);
        args.add(modelId);
        addTenantArg(args);
        return db.update("UPDATE jet_process_model SET status='DRAFT' WHERE model_key=? AND id<>?" + tenantClause(),
                toArray(args));
    }

    public List<Map<String, Object>> listModels(String category, int pageNum, int pageSize) {
        StringBuilder sql = new StringBuilder("SELECT * FROM jet_process_model WHERE status<>'DELETED'");
        List<Object> args = new ArrayList<>();
        if (category != null && !category.isBlank()) {
            sql.append(" AND group_code=?");
            args.add(category);
        }
        sql.append(tenantClause());
        addTenantArg(args);
        sql.append(" ORDER BY updated_at DESC");
        return db.selectPage(sql.toString(), pageNum, pageSize, toArray(args));
    }

    public long countModels(String category) {
        StringBuilder sql = new StringBuilder("SELECT COUNT(*) FROM jet_process_model WHERE status<>'DELETED'");
        List<Object> args = new ArrayList<>();
        if (category != null && !category.isBlank()) {
            sql.append(" AND group_code=?");
            args.add(category);
        }
        sql.append(tenantClause());
        addTenantArg(args);
        return db.count(sql.toString(), toArray(args));
    }

    public int saveForm(String modelId, String formJson, String userId) {
        String formKey = "form-" + modelId;
        // 版本号递增插入（uk_form_key(form_key,version)）：旧实现把 formJson 写进 name、userId 写进 form_json，
        // 且 ON DUPLICATE KEY 只更新 v1 行，导致第三次保存后 getForm 仍读到旧版本。
        // 唯一键兜底并发：两个请求同时取到同一 MAX(version) 时，输的一方重新取版本重试。
        for (int attempt = 0; attempt < VERSION_RETRY_ATTEMPTS; attempt++) {
            long version = db.count("SELECT COALESCE(MAX(version),0)+1 FROM jet_form WHERE form_key=?", formKey);
            List<Object> args = new ArrayList<>();
            args.add(formKey);
            args.add(formKey);
            args.add(formJson);
            args.add(version);
            args.add(currentTenantId());
            try {
                return db.update("INSERT INTO jet_form(form_key,name,form_json,version,tenant_id) VALUES(?,?,?,?,?)",
                        toArray(args));
            } catch (DuplicateKeyException e) {
                if (attempt == VERSION_RETRY_ATTEMPTS - 1) {
                    throw new JetBizException(-1, "表单保存并发冲突，请重试");
                }
                try {
                    Thread.sleep(Math.min(10L, attempt + 1L));
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    throw new JetBizException(-1, "表单保存被中断，请重试");
                }
            }
        }
        throw new JetBizException(-1, "表单保存并发冲突，请重试");
    }

    public Map<String, Object> getForm(String modelId) {
        List<Object> args = new ArrayList<>();
        args.add("form-" + modelId);
        addTenantArg(args);
        return db.selectOne("SELECT * FROM jet_form WHERE form_key=?" + tenantClause()
                + " ORDER BY version DESC LIMIT 1", toArray(args));
    }

    public int saveModelDef(String modelId, String processDefId, String key, String name, int version) {
        return db.update("INSERT INTO jet_model_def(model_id,process_def_id,process_def_key,process_def_name,process_def_version) "
                        + "VALUES(?,?,?,?,?)", modelId, processDefId, key, name, version);
    }

    public List<Map<String, Object>> listDefs(String key) {
        return key == null || key.isBlank()
                ? db.selectList("SELECT * FROM jet_model_def ORDER BY process_def_version DESC LIMIT 100")
                : db.selectList("SELECT * FROM jet_model_def WHERE process_def_key=? ORDER BY process_def_version DESC", key);
    }

    public int tempSave(String modelId, String bpmnXml, String svg) {
        return db.update("UPDATE jet_process_model SET bpmn_xml=?,status='DRAFT' WHERE id=?", bpmnXml, modelId);
    }

    // ---------- 业务绑定 / 分组 ----------
    public Map<String, Object> getConfig(String bizType) {
        List<Object> args = new ArrayList<>();
        args.add(bizType);
        addTenantArg(args);
        return db.selectOne("SELECT * FROM jet_business_binding WHERE business_type=? AND enabled=1" + tenantClause(), toArray(args));
    }

    public int saveConfig(String bizType, String processKey, String version, String name, String userId) {
        List<Object> args = new ArrayList<>();
        args.add(bizType);
        args.add(processKey);
        args.add(version);
        args.add(currentTenantId());
        return db.update("INSERT INTO jet_business_binding(business_type,process_key,process_version,tenant_id) VALUES(?,?,?,?) "
                        + "ON DUPLICATE KEY UPDATE process_key=VALUES(process_key),process_version=VALUES(process_version),enabled=1",
                toArray(args));
    }

    public List<Map<String, Object>> pageConfigs(int pageNum, int pageSize) {
        List<Object> args = new ArrayList<>();
        addTenantArg(args);
        return db.selectPage("SELECT * FROM jet_business_binding WHERE 1=1" + tenantClause()
                + " ORDER BY business_type", pageNum, pageSize, toArray(args));
    }

    public long countConfigs() {
        List<Object> args = new ArrayList<>();
        addTenantArg(args);
        return db.count("SELECT COUNT(*) FROM jet_business_binding WHERE 1=1" + tenantClause(), toArray(args));
    }

    public int addGroup(String keyWord, String name, String tenantId) {
        // 第三参沿用旧接口的 tenantId：上下文有租户时优先用上下文（防伪造），否则回退 API 入参
        String tenant = currentTenantId();
        if (tenant == null || tenant.isBlank()) {
            tenant = tenantId;
        }
        return db.update("INSERT INTO jet_group(group_code,name,parent_code,tenant_id) VALUES(?,?,NULL,?)",
                keyWord, name, tenant);
    }

    public int addGroupUser(String groupCode, String userId) {
        return db.update("INSERT IGNORE INTO jet_group_user(group_code,user_id) VALUES(?,?)", groupCode, userId);
    }

    public List<Map<String, Object>> listGroups() {
        List<Object> args = new ArrayList<>();
        addTenantArg(args);
        return db.selectList("SELECT * FROM jet_group WHERE enabled=1" + tenantClause()
                + " ORDER BY sort,group_code", toArray(args));
    }

    public List<Map<String, Object>> pageGroups(int pageNum, int pageSize) {
        List<Object> args = new ArrayList<>();
        addTenantArg(args);
        return db.selectPage("SELECT * FROM jet_group WHERE enabled=1" + tenantClause()
                + " ORDER BY sort,group_code", pageNum, pageSize, toArray(args));
    }

    public long countGroups() {
        List<Object> args = new ArrayList<>();
        addTenantArg(args);
        return db.count("SELECT COUNT(*) FROM jet_group WHERE enabled=1" + tenantClause(), toArray(args));
    }

    public List<Map<String, Object>> pageGroupUsers(String groupCode, int pageNum, int pageSize) {
        return db.selectPage("SELECT * FROM jet_group_user WHERE group_code=?", pageNum, pageSize, groupCode);
    }

    /** 用户所属候选分组编码（用于待办/可见性查询中的候选组任务匹配）。 */
    public List<String> listGroupCodesByUser(String userId) {
        return db.selectList("SELECT group_code FROM jet_group_user WHERE user_id=?", userId).stream()
                .map(row -> String.valueOf(row.get("group_code")))
                .filter(code -> !code.isBlank() && !"null".equals(code))
                .toList();
    }

    // ---------- 业务单 / 关系人 / 抄送 ----------
    public int insertBusiness(String bizId, String bizType, String businessKey, String processInstanceId,
                              String title, String applyUserId, String formData) {
        List<Object> args = new ArrayList<>();
        args.add(bizId);
        args.add(bizType);
        args.add(businessKey);
        args.add(processInstanceId);
        args.add(title);
        args.add(applyUserId);
        args.add(formData);
        args.add(currentTenantId());
        return db.update("INSERT INTO jet_process_business(biz_id,biz_type,business_key,process_instance_id,"
                        + "title,apply_user_id,form_data,business_status,finished,tenant_id) VALUES(?,?,?,?,?,?,?,1,0,?)",
                toArray(args));
    }

    public Map<String, Object> getBusinessByInstance(String processInstanceId) {
        List<Object> args = new ArrayList<>();
        args.add(processInstanceId);
        addTenantArg(args);
        return db.selectOne("SELECT * FROM jet_process_business WHERE process_instance_id=?" + tenantClause(), toArray(args));
    }

    public Map<String, Object> getBusiness(String bizId, String bizType) {
        List<Object> args = new ArrayList<>();
        args.add(bizId);
        args.add(bizType);
        addTenantArg(args);
        return db.selectOne("SELECT * FROM jet_process_business WHERE biz_id=? AND biz_type=?" + tenantClause(), toArray(args));
    }

    /** 重新提交后把业务单关联到新流程实例，避免 biz_approve_detail/事件 bizId 仍指向已结束实例。 */
    public int updateBusinessProcessInstance(long id, String processInstanceId) {
        return db.update("UPDATE jet_process_business SET process_instance_id=?,business_status=1,finished=0 WHERE id=?",
                processInstanceId, id);
    }

    /** 流程终态回写业务单：business_status 与审批终态码一致，finished 置 1。 */
    public int finishBusiness(String processInstanceId, int businessStatus) {
        return db.update("UPDATE jet_process_business SET business_status=?,finished=1 WHERE process_instance_id=?",
                businessStatus, processInstanceId);
    }

    /** 按业务单号查（不限定 bizType），供 biz_approve_detail 未传 bizType 时使用。 */
    public Map<String, Object> getBusinessByBizId(String bizId) {
        List<Object> args = new ArrayList<>();
        args.add(bizId);
        addTenantArg(args);
        return db.selectOne("SELECT * FROM jet_process_business WHERE biz_id=?" + tenantClause()
                + " ORDER BY id DESC LIMIT 1", toArray(args));
    }

    public int insertTasker(String processInstanceId, String taskId, String userId, String takerType) {
        return db.update("INSERT INTO jet_task_relation(process_instance_id,task_id,user_id,taker_type) VALUES(?,?,?,?)",
                processInstanceId, taskId, userId, takerType);
    }

    /** 流程关系人留痕：用于已结束流程的可见性判断（运行时任务已删除）。 */
    public long countTaskRelation(String processInstanceId, String userId) {
        if (processInstanceId == null || userId == null) return 0L;
        return db.count("SELECT COUNT(*) FROM jet_task_relation WHERE process_instance_id=? AND user_id=?",
                processInstanceId, userId);
    }

    /** 最近一次动作留痕时间（催办频控用）。 */
    public java.util.Date lastTakerTime(String processInstanceId, String takerType) {
        Map<String, Object> row = db.selectOne("SELECT MAX(opt_time) AS t FROM jet_task_relation WHERE process_instance_id=? AND taker_type=?",
                processInstanceId, takerType);
        Object v = row == null ? null : row.get("t");
        if (v instanceof java.util.Date d) return d;
        // 部分数据库驱动（H2 / 新版 JDBC）会把 DATETIME 返回为 java.time 类型
        if (v instanceof java.time.LocalDateTime ldt) {
            return java.util.Date.from(ldt.atZone(java.time.ZoneId.systemDefault()).toInstant());
        }
        if (v instanceof java.time.OffsetDateTime odt) {
            return java.util.Date.from(odt.toInstant());
        }
        if (v instanceof java.time.ZonedDateTime zdt) {
            return java.util.Date.from(zdt.toInstant());
        }
        if (v instanceof Number n) {
            return new java.util.Date(n.longValue());
        }
        return null;
    }

    /** 抄送：排除发起人自己 + 同实例同人去重（依赖 uk 唯一键，INSERT IGNORE）。 */
    public int addCc(String processInstanceId, String fromUserId, String toUserId) {
        if (toUserId == null || toUserId.isBlank() || toUserId.equals(fromUserId)) {
            return 0;
        }
        List<Object> args = new ArrayList<>();
        args.add(processInstanceId);
        args.add(fromUserId);
        args.add(toUserId);
        args.add(currentTenantId());
        args.add(processInstanceId);
        args.add(toUserId);
        return db.update("INSERT IGNORE INTO jet_flow_cc(process_instance_id,from_user_id,to_user_id,tenant_id) "
                + "SELECT ?,?,?,? FROM DUAL WHERE NOT EXISTS(SELECT 1 FROM jet_flow_cc WHERE process_instance_id=? AND to_user_id=?)",
                toArray(args));
    }

    public List<Map<String, Object>> listCc(String toUserId, int unreadOnly, int pageNum, int pageSize) {
        StringBuilder sql = new StringBuilder("SELECT * FROM jet_flow_cc WHERE to_user_id=?");
        List<Object> args = new ArrayList<>();
        args.add(toUserId);
        if (unreadOnly > 0) sql.append(" AND read_flag=0");
        sql.append(tenantClause());
        addTenantArg(args);
        sql.append(" ORDER BY cc_time DESC");
        return db.selectPage(sql.toString(), pageNum, pageSize, toArray(args));
    }

    public int markCcRead(String ccId) {
        return db.update("UPDATE jet_flow_cc SET read_flag=1 WHERE id=?", ccId);
    }

    /** 校验抄送记录归属：id 与接收人同时匹配才算有效。 */
    public long ccCountForUser(String ccId, String toUserId) {
        return db.count("SELECT COUNT(*) FROM jet_flow_cc WHERE id=? AND to_user_id=?", ccId, toUserId);
    }

    public long ccCount(String toUserId, int unreadOnly) {
        List<Object> args = new ArrayList<>();
        args.add(toUserId);
        StringBuilder sql = new StringBuilder("SELECT COUNT(*) FROM jet_flow_cc WHERE to_user_id=?");
        if (unreadOnly > 0) sql.append(" AND read_flag=0");
        sql.append(tenantClause());
        addTenantArg(args);
        return db.count(sql.toString(), toArray(args));
    }

    public long ccUnreadCount(String toUserId) {
        return ccCount(toUserId, 1);
    }

    // ---------- 本地消息表（Kafka / 进程内事件共用） ----------
    public int insertMessage(String msgId, String piid, String bizType, String bizId, int status,
                             String eventJson, String topic) {
        // status 列固定 0（待发送），retry_count=0、next_retry_time=NOW()；状态位由 markMessage 更新
        return db.update("INSERT INTO jet_flow_message_log(msg_id,process_instance_id,biz_type,biz_id,"
                        + "process_status,event_data,topic,status,retry_count,next_retry_time) "
                        + "VALUES(?,?,?,?,?,?,?,0,0,NOW())",
                msgId, piid, bizType, bizId, status, eventJson, topic);
    }

    public Map<String, Object> getMessage(String msgId) {
        return db.selectOne("SELECT * FROM jet_flow_message_log WHERE msg_id=?", msgId);
    }

    public int markMessage(int status, int attempts, String error, String msgId) {
        return markMessage(status, attempts, error, 0, msgId);
    }

    /** 失败时写入下次可重试时间，否则 retryCandidates 每个扫描周期都会重复捞同一条消息。 */
    public int markMessage(int status, int attempts, String error, int retryDelaySeconds, String msgId) {
        return db.update("UPDATE jet_flow_message_log SET status=?,retry_count=?,fail_reason=?,"
                        + "next_retry_time=DATE_ADD(NOW(), INTERVAL ? SECOND),update_time=NOW() WHERE msg_id=?",
                status, attempts, truncate(error), Math.max(0, retryDelaySeconds), msgId);
    }

    public boolean eventReceived(String msgId) {
        return db.count("SELECT COUNT(*) FROM jet_flow_event_idempotent WHERE msg_id=?", msgId) > 0;
    }

    public int markEventReceived(com.cqcnihao.bigx.flowjet.common.event.ProcessStatusChangedEvent event) {
        return db.update("INSERT IGNORE INTO jet_flow_event_idempotent(msg_id,process_instance_id,biz_type,biz_id) VALUES(?,?,?,?)",
                event.msgId(), event.processInstanceId(), event.bizType(), event.bizId());
    }

    public List<Map<String, Object>> retryCandidates(int maxRetry, int batchSize) {
        int safeBatch = Math.max(1, Math.min(batchSize, 500));
        return db.selectList("SELECT * FROM jet_flow_message_log WHERE status IN (0,2) AND retry_count<? "
                        + "AND next_retry_time<=NOW() ORDER BY create_time LIMIT " + safeBatch, maxRetry);
    }

    public List<Map<String, Object>> listMessages(String status, int pageNum, int pageSize) {
        String sql = "SELECT * FROM jet_flow_message_log";
        if (status != null && !status.isBlank()) {
            sql += " WHERE status=?";
            return db.selectPage(sql + " ORDER BY create_time DESC", pageNum, pageSize, status);
        }
        return db.selectPage(sql + " ORDER BY create_time DESC", pageNum, pageSize);
    }

    public List<Map<String, Object>> deadLetters(int limit) {
        int safeLimit = Math.max(1, Math.min(limit, 500));
        return db.selectList("SELECT * FROM jet_flow_message_log WHERE status=3 ORDER BY create_time DESC LIMIT " + safeLimit);
    }

    public int resetMessage(String msgId) {
        return db.update("UPDATE jet_flow_message_log SET status=0,retry_count=0,fail_reason=NULL,next_retry_time=NOW() WHERE msg_id=?", msgId);
    }

    private static String truncate(String value) {
        if (value == null) return null;
        return value.length() > 900 ? value.substring(0, 900) : value;
    }
}
