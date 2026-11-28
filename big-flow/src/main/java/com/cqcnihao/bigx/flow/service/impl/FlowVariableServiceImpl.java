package com.cqcnihao.bigx.flow.service.impl;

import com.cqcnihao.bigx.core.exception.BusinessException;
import com.cqcnihao.bigx.flow.entity.FlowInstance;
import com.cqcnihao.bigx.flow.mapper.FlowInstanceMapper;
import com.cqcnihao.bigx.flow.service.FlowVariableService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.extern.slf4j.Slf4j;
import org.flowable.engine.HistoryService;
import org.flowable.engine.RuntimeService;
import org.flowable.variable.api.history.HistoricVariableInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 流程变量服务实现
 * 
 * @author bigweb
 */
@Slf4j
@Service
public class FlowVariableServiceImpl implements FlowVariableService {

    @Autowired
    private RuntimeService runtimeService;

    @Autowired
    private HistoryService historyService;

    @Autowired
    private FlowInstanceMapper flowInstanceMapper;

    @Override
    public Map<String, Object> getVariables(Long instanceId) {
        // 查询本地流程实例
        FlowInstance flowInstance = flowInstanceMapper.selectById(instanceId);
        if (flowInstance == null) {
            throw new BusinessException("404", "流程实例不存在: " + instanceId);
        }

        String processInstanceId = flowInstance.getProcessInstanceId();
        if (processInstanceId == null || processInstanceId.isEmpty()) {
            throw new BusinessException("400", "流程实例未关联Flowable实例");
        }

        try {
            // 从 Flowable 获取运行时变量
            Map<String, Object> variables = runtimeService.getVariables(processInstanceId);
            return variables;
        } catch (Exception e) {
            log.error("获取流程变量失败: instanceId={}", instanceId, e);
            // S11：内部异常细节只进日志，客户端返回固定业务文案
            throw new BusinessException("500", "获取流程变量失败，请稍后重试");
        }
    }

    @Override
    public Object getVariable(Long instanceId, String variableName) {
        // 查询本地流程实例
        FlowInstance flowInstance = flowInstanceMapper.selectById(instanceId);
        if (flowInstance == null) {
            throw new BusinessException("404", "流程实例不存在: " + instanceId);
        }

        String processInstanceId = flowInstance.getProcessInstanceId();
        if (processInstanceId == null || processInstanceId.isEmpty()) {
            throw new BusinessException("400", "流程实例未关联Flowable实例");
        }

        try {
            // 从 Flowable 获取指定变量
            return runtimeService.getVariable(processInstanceId, variableName);
        } catch (Exception e) {
            log.error("获取流程变量失败: instanceId={}, variableName={}", instanceId, variableName, e);
            // S11：内部异常细节只进日志，客户端返回固定业务文案
            throw new BusinessException("500", "获取流程变量失败，请稍后重试");
        }
    }

    @Override
    public void setVariable(Long instanceId, String variableName, Object variableValue) {
        // 查询本地流程实例
        FlowInstance flowInstance = flowInstanceMapper.selectById(instanceId);
        if (flowInstance == null) {
            throw new BusinessException("404", "流程实例不存在: " + instanceId);
        }

        String processInstanceId = flowInstance.getProcessInstanceId();
        if (processInstanceId == null || processInstanceId.isEmpty()) {
            throw new BusinessException("400", "流程实例未关联Flowable实例");
        }

        try {
            // 设置变量到 Flowable
            runtimeService.setVariable(processInstanceId, variableName, variableValue);
            log.info("设置流程变量成功: instanceId={}, variableName={}", instanceId, variableName);
        } catch (Exception e) {
            log.error("设置流程变量失败: instanceId={}, variableName={}", instanceId, variableName, e);
            // S11：内部异常细节只进日志，客户端返回固定业务文案
            throw new BusinessException("500", "设置流程变量失败，请稍后重试");
        }
    }

    @Override
    public void setVariables(Long instanceId, Map<String, Object> variables) {
        // 查询本地流程实例
        FlowInstance flowInstance = flowInstanceMapper.selectById(instanceId);
        if (flowInstance == null) {
            throw new BusinessException("404", "流程实例不存在: " + instanceId);
        }

        String processInstanceId = flowInstance.getProcessInstanceId();
        if (processInstanceId == null || processInstanceId.isEmpty()) {
            throw new BusinessException("400", "流程实例未关联Flowable实例");
        }

        try {
            // 批量设置变量到 Flowable
            runtimeService.setVariables(processInstanceId, variables);
            log.info("批量设置流程变量成功: instanceId={}, count={}", instanceId, variables.size());
        } catch (Exception e) {
            log.error("批量设置流程变量失败: instanceId={}", instanceId, e);
            // S11：内部异常细节只进日志，客户端返回固定业务文案
            throw new BusinessException("500", "批量设置流程变量失败，请稍后重试");
        }
    }

    @Override
    public void removeVariable(Long instanceId, String variableName) {
        // 查询本地流程实例
        FlowInstance flowInstance = flowInstanceMapper.selectById(instanceId);
        if (flowInstance == null) {
            throw new BusinessException("404", "流程实例不存在: " + instanceId);
        }

        String processInstanceId = flowInstance.getProcessInstanceId();
        if (processInstanceId == null || processInstanceId.isEmpty()) {
            throw new BusinessException("400", "流程实例未关联Flowable实例");
        }

        try {
            // 从 Flowable 删除变量
            runtimeService.removeVariable(processInstanceId, variableName);
            log.info("删除流程变量成功: instanceId={}, variableName={}", instanceId, variableName);
        } catch (Exception e) {
            log.error("删除流程变量失败: instanceId={}, variableName={}", instanceId, variableName, e);
            // S11：内部异常细节只进日志，客户端返回固定业务文案
            throw new BusinessException("500", "删除流程变量失败，请稍后重试");
        }
    }

    @Override
    public List<Map<String, Object>> getVariableHistory(Long instanceId) {
        // 查询本地流程实例
        FlowInstance flowInstance = flowInstanceMapper.selectById(instanceId);
        if (flowInstance == null) {
            throw new BusinessException("404", "流程实例不存在: " + instanceId);
        }

        String processInstanceId = flowInstance.getProcessInstanceId();
        if (processInstanceId == null || processInstanceId.isEmpty()) {
            throw new BusinessException("400", "流程实例未关联Flowable实例");
        }

        try {
            // 从 Flowable 历史服务获取变量历史
            List<HistoricVariableInstance> historicVariables = historyService
                    .createHistoricVariableInstanceQuery()
                    .processInstanceId(processInstanceId)
                    .list();

            return historicVariables.stream()
                    .map(hv -> {
                        Map<String, Object> map = new HashMap<>();
                        map.put("variableName", hv.getVariableName());
                        map.put("variableValue", hv.getValue());
                        map.put("variableType", hv.getVariableTypeName());
                        map.put("createTime", hv.getCreateTime());
                        map.put("taskId", hv.getTaskId());
                        map.put("executionId", hv.getExecutionId());
                        return map;
                    })
                    .sorted((a, b) -> ((Date) b.get("createTime")).compareTo((Date) a.get("createTime")))
                    .collect(Collectors.toList());
        } catch (Exception e) {
            log.error("获取流程变量历史失败: instanceId={}", instanceId, e);
            // S11：内部异常细节只进日志，客户端返回固定业务文案
            throw new BusinessException("500", "获取流程变量历史失败，请稍后重试");
        }
    }

    @Override
    public List<Long> searchInstancesByVariable(String variableName, Object variableValue) {
        try {
            // 使用 Flowable 查询匹配变量的流程实例
            List<org.flowable.engine.history.HistoricProcessInstance> instances = historyService
                    .createHistoricProcessInstanceQuery()
                    .variableValueEquals(variableName, variableValue)
                    .list();

            // 提取本地流程实例ID
            List<String> processInstanceIds = instances.stream()
                    .map(org.flowable.engine.history.HistoricProcessInstance::getId)
                    .collect(Collectors.toList());

            if (processInstanceIds.isEmpty()) {
                return Collections.emptyList();
            }

            // 查询本地流程实例
            LambdaQueryWrapper<FlowInstance> wrapper = new LambdaQueryWrapper<>();
            wrapper.in(FlowInstance::getProcessInstanceId, processInstanceIds);
            List<FlowInstance> flowInstances = flowInstanceMapper.selectList(wrapper);

            return flowInstances.stream()
                    .map(FlowInstance::getId)
                    .collect(Collectors.toList());
        } catch (Exception e) {
            log.error("根据变量搜索流程实例失败: variableName={}, variableValue={}", variableName, variableValue, e);
            // S11：内部异常细节只进日志，客户端返回固定业务文案
            throw new BusinessException("500", "搜索流程实例失败，请稍后重试");
        }
    }
}
