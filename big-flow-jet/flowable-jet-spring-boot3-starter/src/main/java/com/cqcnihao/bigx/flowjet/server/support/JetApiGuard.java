package com.cqcnihao.bigx.flowjet.server.support;

import com.cqcnihao.bigx.flowjet.core.service.JetFlowTaskService;
import com.cqcnihao.bigx.flowjet.server.JetProperties;

/** core API 的统一权限守卫：弥补 /flow_jet/** 直接进入 service 时缺少鉴权的问题。 */
public class JetApiGuard {

    private final JetProperties properties;
    private final JetFlowTaskService taskService;

    public JetApiGuard(JetProperties properties, JetFlowTaskService taskService) {
        this.properties = properties;
        this.taskService = taskService;
    }

    public void requireAdmin() {
        JetIdentity identity = JetIdentity.current();
        if (identity != null && !identity.hasRole("flow:admin")
                && !identity.hasPermission("flow:model:edit")) {
            throw new JetException("403", "无模型管理权限");
        }
    }

    public void assertCanHandle(String taskId, String userId) {
        if (!properties.isDataScopeEnabled() || isPrivileged()) return;
        requireUser(userId, "审批");
        if (!taskService.canHandle(taskId, userId)) {
            throw new JetException("403", "仅当前任务办理人或候选人可处理该任务");
        }
    }

    public void assertCanHandleProcess(String processInstanceId, String userId) {
        if (!properties.isDataScopeEnabled() || isPrivileged()) return;
        requireUser(userId, "审批");
        if (!taskService.canHandleProcess(processInstanceId, userId)) {
            throw new JetException("403", "仅当前任务办理人或候选人可处理该任务");
        }
    }

    public void assertInitiator(String processInstanceId, String userId) {
        if (!properties.isDataScopeEnabled() || isPrivileged()) return;
        requireUser(userId, "发起");
        if (!taskService.isInitiator(processInstanceId, userId)) {
            throw new JetException("403", "仅发起人可操作该流程");
        }
    }

    public void assertVisible(String processInstanceId, String userId) {
        if (!properties.isDataScopeEnabled() || isPrivileged()) return;
        requireUser(userId, "查看");
        if (!taskService.isVisible(processInstanceId, userId)) {
            throw new JetException("403", "无权访问该流程");
        }
    }

    private boolean isPrivileged() {
        JetIdentity identity = JetIdentity.current();
        return identity != null && (identity.hasRole("flow:admin") || identity.hasRole("flow:signed"));
    }

    private void requireUser(String userId, String action) {
        if (userId == null || userId.isBlank()) {
            throw new JetException("401", "缺少身份信息，无法校验" + action + "权限");
        }
    }
}
