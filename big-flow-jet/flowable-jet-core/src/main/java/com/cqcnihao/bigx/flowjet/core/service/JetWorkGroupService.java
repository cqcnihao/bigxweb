package com.cqcnihao.bigx.flowjet.core.service;

import com.cqcnihao.bigx.flowjet.common.FlowUser;
import com.cqcnihao.bigx.flowjet.common.JetBizException;
import com.cqcnihao.bigx.flowjet.core.db.JetBizDao;
import com.cqcnihao.bigx.flowjet.core.spi.UserFindProvider;

import java.util.List;
import java.util.Map;

/** 分组与候选人：对应 /flow_jet/group 的 6 个能力。 */
public class JetWorkGroupService {

    private final JetBizDao dao;
    private final UserFindProvider userFindProvider;

    public JetWorkGroupService(JetBizDao dao, UserFindProvider userFindProvider) {
        this.dao = dao;
        this.userFindProvider = userFindProvider;
    }

    public Map<String, Object> page(int pageNum, int pageSize) {
        return Map.of("records", dao.pageGroups(pageNum, pageSize), "total", dao.countGroups(),
                "pageNum", pageNum, "pageSize", pageSize);
    }

    public List<Map<String, Object>> list() {
        return dao.listGroups();
    }

    public Map<String, Object> add(String keyWord, String name, String tenantId) {
        if (keyWord == null || keyWord.isBlank() || name == null || name.isBlank()) {
            throw new JetBizException(-1, "groupCode 与 name 必填");
        }
        try {
            dao.addGroup(keyWord, name, tenantId);
        } catch (org.springframework.dao.DuplicateKeyException e) {
            // jet_group 主键 group_code：重复添加由唯一键冲突转为业务错误，避免 500
            throw new JetBizException(-1, "分组已存在: " + keyWord);
        }
        return Map.of("groupCode", keyWord, "name", name);
    }

    public Map<String, Object> addGroupUser(String groupCode, String userId) {
        if (groupCode == null || groupCode.isBlank() || userId == null || userId.isBlank()) {
            throw new JetBizException(-1, "groupCode 与 userId 必填");
        }
        dao.addGroupUser(groupCode, userId);
        return Map.of("groupCode", groupCode, "userId", userId);
    }

    public Map<String, Object> pageGroupUsers(String groupCode, int pageNum, int pageSize) {
        return Map.of("records", dao.pageGroupUsers(groupCode, pageNum, pageSize),
                "pageNum", pageNum, "pageSize", pageSize);
    }

    public List<FlowUser> searchUser(String keyword) {
        if (userFindProvider == null) {
            throw new JetBizException(-1, "未注册 UserFindProvider，无法搜索用户");
        }
        return userFindProvider.search(keyword);
    }
}
