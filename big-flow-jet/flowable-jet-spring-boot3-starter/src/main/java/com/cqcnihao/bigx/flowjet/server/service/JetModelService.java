package com.cqcnihao.bigx.flowjet.server.service;

import com.cqcnihao.bigx.flowjet.common.FlowUser;
import com.cqcnihao.bigx.flowjet.common.FlowUserContext;
import com.cqcnihao.bigx.flowjet.server.JetProperties;
import com.cqcnihao.bigx.flowjet.server.support.JetException;
import com.cqcnihao.bigx.flowjet.server.support.JetIdentity;
import com.cqcnihao.bigx.flowjet.server.support.JetJdbcHelper;
import org.springframework.dao.DuplicateKeyException;
import org.flowable.engine.RepositoryService;
import org.flowable.engine.repository.Deployment;
import org.flowable.engine.repository.ProcessDefinition;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 模型 / 表单 / 分组 / 业务绑定：一个模型绑定一份 formJson，业务类型绑定一个流程版本。由自动配置装配。 */
public class JetModelService {

    private static final int VERSION_RETRY_ATTEMPTS = 20;

    private final JetJdbcHelper db;
    private final RepositoryService repositoryService;
    private final JetProperties properties;

    public JetModelService(JetJdbcHelper db, RepositoryService repositoryService, JetProperties properties) {
        this.db = db;
        this.repositoryService = repositoryService;
        this.properties = properties;
    }

    public Object saveModel(String modelKey, String name, String groupCode, String formKey,
                            String formJson, String bpmnXml) {
        requireAdmin();
        if (modelKey == null || modelKey.isBlank()) {
            throw new JetException("400", "modelKey 不能为空");
        }
        if (name == null || name.isBlank()) {
            throw new JetException("400", "name 不能为空");
        }
        for (int attempt = 0; attempt < VERSION_RETRY_ATTEMPTS; attempt++) {
            int version = nextVersion("jet_process_model", "model_key", modelKey);
            try {
                db.update("INSERT INTO jet_process_model(model_key,name,group_code,form_key,form_json,bpmn_xml,version,status,created_by,tenant_id) "
                                + "VALUES(?,?,?,?,?,?,?,'DRAFT',?,?)",
                        modelKey, name, groupCode, formKey, formJson, bpmnXml, version, operator(), currentTenantId());
                return detail(modelKey, version);
            } catch (DuplicateKeyException e) {
                if (attempt == VERSION_RETRY_ATTEMPTS - 1) {
                    throw new JetException("409", "模型保存并发冲突，请重试");
                }
                backoff(attempt);
            }
        }
        throw new JetException("409", "模型保存并发冲突，请重试");
    }

    public Object detail(String modelKey, Integer version) {
        List<Object> args = new ArrayList<>();
        StringBuilder sql = new StringBuilder("SELECT * FROM jet_process_model WHERE model_key=?");
        args.add(modelKey);
        if (version != null) {
            sql.append(" AND version=?");
            args.add(version);
        }
        appendTenantFilter(sql, args);
        if (version == null) {
            sql.append(" ORDER BY version DESC LIMIT 1");
        }
        List<Map<String, Object>> rows = db.query(sql.toString(), args.toArray());
        if (rows.isEmpty()) {
            throw new JetException("404", "模型不存在: " + modelKey);
        }
        return rows.get(0);
    }

    public List<Map<String, Object>> models(String groupCode) {
        List<Object> args = new ArrayList<>();
        StringBuilder sql = new StringBuilder(
                "SELECT id,model_key,name,group_code,form_key,version,status,updated_at FROM jet_process_model WHERE 1=1");
        if (groupCode != null && !groupCode.isBlank()) {
            sql.append(" AND group_code=?");
            args.add(groupCode);
        }
        appendTenantFilter(sql, args);
        sql.append(" ORDER BY updated_at DESC LIMIT 200");
        return db.query(sql.toString(), args.toArray());
    }

    public Object saveForm(String formKey, String name, String formJson) {
        requireAdmin();
        if (formKey == null || formKey.isBlank()) {
            throw new JetException("400", "formKey 不能为空");
        }
        if (formJson == null || formJson.isBlank()) {
            throw new JetException("400", "formJson 不能为空");
        }
        if (name == null || name.isBlank()) {
            name = formKey;
        }
        for (int attempt = 0; attempt < VERSION_RETRY_ATTEMPTS; attempt++) {
            int version = nextVersion("jet_form", "form_key", formKey);
            try {
                db.update("INSERT INTO jet_form(form_key,name,form_json,version,tenant_id) VALUES(?,?,?,?,?)",
                        formKey, name, formJson, version, currentTenantId());
                return db.query("SELECT form_key,name,form_json,version FROM jet_form WHERE form_key=? AND version=?",
                        formKey, version).get(0);
            } catch (DuplicateKeyException e) {
                if (attempt == VERSION_RETRY_ATTEMPTS - 1) {
                    throw new JetException("409", "表单保存并发冲突，请重试");
                }
                backoff(attempt);
            }
        }
        throw new JetException("409", "表单保存并发冲突，请重试");
    }

    public Object form(String formKey) {
        List<Object> args = new ArrayList<>();
        args.add(formKey);
        StringBuilder sql = new StringBuilder(
                "SELECT form_key,name,form_json,version FROM jet_form WHERE form_key=?");
        appendTenantFilter(sql, args);
        sql.append(" ORDER BY version DESC LIMIT 1");
        List<Map<String, Object>> rows = db.query(sql.toString(), args.toArray());
        if (rows.isEmpty()) {
            throw new JetException("404", "表单不存在: " + formKey);
        }
        return rows.get(0);
    }

    /** 表单列表：每个 form_key 只返回最新版本，供表单设计器与流程模型绑定使用。 */
    public List<Map<String, Object>> forms() {
        List<Object> args = new ArrayList<>();
        StringBuilder sql = new StringBuilder(
                "SELECT form_key,name,form_json,version,updated_at FROM jet_form WHERE 1=1");
        appendTenantFilter(sql, args);
        sql.append(" ORDER BY updated_at DESC,form_key,version DESC");
        Map<String, Map<String, Object>> latest = new LinkedHashMap<>();
        for (Map<String, Object> row : db.query(sql.toString(), args.toArray())) {
            latest.putIfAbsent(String.valueOf(row.get("form_key")), row);
        }
        return new ArrayList<>(latest.values());
    }

    public Object saveGroup(String groupCode, String name, String parentCode, int sort) {
        requireAdmin();
        if (groupCode == null || groupCode.isBlank() || name == null || name.isBlank()) {
            throw new JetException("400", "groupCode 与 name 不能为空");
        }
        db.update("INSERT INTO jet_group(group_code,name,parent_code,sort,tenant_id) VALUES(?,?,?,?,?) "
                        + "ON DUPLICATE KEY UPDATE name=VALUES(name),parent_code=VALUES(parent_code),sort=VALUES(sort),"
                        + "tenant_id=COALESCE(VALUES(tenant_id),tenant_id),enabled=1",
                groupCode, name, parentCode, sort, currentTenantId());
        return db.query("SELECT * FROM jet_group WHERE group_code=?", groupCode).get(0);
    }

    public List<Map<String, Object>> groups() {
        List<Object> args = new ArrayList<>();
        StringBuilder sql = new StringBuilder("SELECT * FROM jet_group WHERE enabled=1");
        appendTenantFilter(sql, args);
        sql.append(" ORDER BY sort,group_code");
        return db.query(sql.toString(), args.toArray());
    }

    public Object bindBusiness(String businessType, String processKey, String processVersion) {
        requireAdmin();
        if (businessType == null || businessType.isBlank() || processKey == null || processKey.isBlank()) {
            throw new JetException("400", "businessType 与 processKey 不能为空");
        }
        db.update("INSERT INTO jet_business_binding(business_type,process_key,process_version,tenant_id) VALUES(?,?,?,?) "
                        + "ON DUPLICATE KEY UPDATE process_key=VALUES(process_key),process_version=VALUES(process_version),"
                        + "tenant_id=COALESCE(VALUES(tenant_id),tenant_id),enabled=1",
                businessType, processKey, processVersion, currentTenantId());
        return db.query("SELECT * FROM jet_business_binding WHERE business_type=?", businessType).get(0);
    }

    public ProcessDefinition resolveDefinition(String businessType) {
        List<Object> args = new ArrayList<>();
        args.add(businessType);
        StringBuilder sql = new StringBuilder(
                "SELECT process_key,process_version FROM jet_business_binding WHERE business_type=? AND enabled=1");
        appendTenantFilter(sql, args);
        Map<String, Object> binding = db.query(sql.toString(), args.toArray())
                .stream().findFirst().orElseThrow(() -> new JetException("404", "业务类型未绑定流程: " + businessType));
        String key = String.valueOf(binding.get("process_key"));
        Object version = binding.get("process_version");
        String versionText = version == null ? "" : String.valueOf(version).trim();
        if (!versionText.isEmpty()) {
            int versionNumber;
            try {
                versionNumber = Integer.parseInt(versionText);
            } catch (NumberFormatException e) {
                throw new JetException("409", "业务类型绑定的流程版本非法: " + versionText);
            }
            return repositoryService.createProcessDefinitionQuery()
                    .processDefinitionKey(key).processDefinitionVersion(versionNumber).singleResult();
        }
        return repositoryService.createProcessDefinitionQuery()
                .processDefinitionKey(key).latestVersion().singleResult();
    }

    /** 部署模型：流程定义版本由 Flowable 递增，业务侧绑定指定版本；version 为空时部署最新版本。 */
    @Transactional
    public Object deploy(String modelKey, Integer version) {
        requireAdmin();
        List<Object> args = new ArrayList<>();
        StringBuilder sql = new StringBuilder("SELECT bpmn_xml,version FROM jet_process_model WHERE model_key=?");
        args.add(modelKey);
        if (version != null) {
            sql.append(" AND version=?");
            args.add(version);
        }
        appendTenantFilter(sql, args);
        if (version == null) {
            sql.append(" ORDER BY version DESC LIMIT 1");
        }
        Map<String, Object> row = db.query(sql.toString(), args.toArray()).stream().findFirst()
                .orElseThrow(() -> new JetException("404", "模型版本不存在"));
        int versionValue = ((Number) row.get("version")).intValue();
        String xml = String.valueOf(row.get("bpmn_xml"));
        if (xml.isBlank() || (!xml.contains("<definitions") && !xml.contains(":definitions"))) {
            throw new JetException("400", "BPMN XML 无效");
        }
        Deployment deployment = repositoryService.createDeployment()
                .name(modelKey + "-v" + versionValue).key(modelKey)
                .addString(modelKey + "-" + versionValue + ".bpmn20.xml", xml).deploy();
        List<Object> resetArgs = new ArrayList<>();
        resetArgs.add(modelKey);
        resetArgs.add(versionValue);
        StringBuilder resetSql = new StringBuilder("UPDATE jet_process_model SET status='DRAFT' WHERE model_key=? AND version<>?");
        appendTenantFilter(resetSql, resetArgs);
        db.update(resetSql.toString(), resetArgs.toArray());
        db.update("UPDATE jet_process_model SET status='DEPLOYED' WHERE model_key=? AND version=?",
                modelKey, versionValue);
        return Map.of("deploymentId", deployment.getId(), "modelKey", modelKey, "version", versionValue);
    }

    private void backoff(int attempt) {
        try {
            Thread.sleep(Math.min(10L, attempt + 1L));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new JetException("409", "保存被中断，请重试");
        }
    }

    /** 取下一个版本号；唯一键 uk_model_key/uk_form_key 在并发插入时兜底，冲突后由调用方重试。 */
    private int nextVersion(String table, String keyColumn, String key) {
        Map<String, Object> last = db.query(
                "SELECT version FROM " + table + " WHERE " + keyColumn + "=? ORDER BY version DESC LIMIT 1", key)
                .stream().findFirst().orElse(Map.of());
        return last.isEmpty() ? 1 : ((Number) last.get("version")).intValue() + 1;
    }

    private String currentTenantId() {
        if (properties == null || !properties.isTenantEnabled()) {
            return null;
        }
        FlowUser user = FlowUserContext.get();
        String tenantId = user == null ? null : user.getTenantId();
        return tenantId == null || tenantId.isBlank() ? null : tenantId;
    }

    /** 与 JetBizDao 一致的租户读过滤：tenant_id = ? OR tenant_id IS NULL。 */
    private void appendTenantFilter(StringBuilder sql, List<Object> args) {
        String tenantId = currentTenantId();
        if (tenantId != null) {
            sql.append(" AND (tenant_id=? OR tenant_id IS NULL)");
            args.add(tenantId);
        }
    }

    private void requireAdmin() {
        JetIdentity identity = JetIdentity.current();
        if (identity != null && !identity.hasRole("flow:admin") && !identity.hasPermission("flow:model:edit")) {
            throw new JetException("403", "无模型管理权限");
        }
    }

    private String operator() {
        FlowUser user = FlowUserContext.get();
        if (user != null && user.idAsString() != null && !user.idAsString().isBlank()) {
            return user.idAsString();
        }
        JetIdentity identity = JetIdentity.current();
        return identity == null ? null : identity.userId();
    }
}
