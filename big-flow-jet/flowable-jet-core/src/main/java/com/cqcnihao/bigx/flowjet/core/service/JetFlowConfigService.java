package com.cqcnihao.bigx.flowjet.core.service;

import com.cqcnihao.bigx.flowjet.core.db.JetBizDao;

import java.util.List;
import java.util.Map;

/** 业务类型与流程版本绑定：对应 /flow_jet/config 的 4 个能力。 */
public class JetFlowConfigService {

    private final JetBizDao dao;

    public JetFlowConfigService(JetBizDao dao) { this.dao = dao; }

    public Map<String, Object> page(int pageNum, int pageSize) {
        List<Map<String, Object>> rows = dao.pageConfigs(pageNum, pageSize);
        return Map.of("records", rows, "total", dao.countConfigs(), "pageNum", pageNum, "pageSize", pageSize);
    }

    public List<Map<String, Object>> versionList(String processKey) {
        return dao.listDefs(processKey);
    }

    public Map<String, Object> flowConfig(String bizType) {
        Map<String, Object> config = dao.getConfig(bizType);
        return config == null ? Map.of() : config;
    }

    public Map<String, Object> saveConfig(String bizType, String processKey, String version, String name) {
        if (bizType == null || bizType.isBlank() || processKey == null || processKey.isBlank()) {
            throw new com.cqcnihao.bigx.flowjet.common.JetBizException(-1, "bizType 与 processKey 必须填写");
        }
        String safeVersion = version == null || version.isBlank() ? null : version.trim();
        dao.saveConfig(bizType, processKey, safeVersion, name == null || name.isBlank() ? bizType : name, operator());
        return dao.getConfig(bizType);
    }

    private String operator() {
        com.cqcnihao.bigx.flowjet.common.FlowUser user =
                com.cqcnihao.bigx.flowjet.common.FlowUserContext.get();
        return user == null || user.idAsString() == null ? "system" : user.idAsString();
    }
}
