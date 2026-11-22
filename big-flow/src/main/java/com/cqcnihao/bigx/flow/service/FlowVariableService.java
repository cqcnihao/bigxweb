package com.cqcnihao.bigx.flow.service;

import java.util.List;
import java.util.Map;

/**
 * 流程变量服务接口
 * 
 * @author bigweb
 */
public interface FlowVariableService {

    /**
     * 获取流程实例的所有变量
     * 
     * @param instanceId 流程实例ID
     * @return 变量Map
     */
    Map<String, Object> getVariables(Long instanceId);

    /**
     * 获取流程实例的指定变量
     * 
     * @param instanceId 流程实例ID
     * @param variableName 变量名
     * @return 变量值
     */
    Object getVariable(Long instanceId, String variableName);

    /**
     * 设置流程实例变量
     * 
     * @param instanceId 流程实例ID
     * @param variableName 变量名
     * @param variableValue 变量值
     */
    void setVariable(Long instanceId, String variableName, Object variableValue);

    /**
     * 批量设置流程实例变量
     * 
     * @param instanceId 流程实例ID
     * @param variables 变量Map
     */
    void setVariables(Long instanceId, Map<String, Object> variables);

    /**
     * 删除流程实例变量
     * 
     * @param instanceId 流程实例ID
     * @param variableName 变量名
     */
    void removeVariable(Long instanceId, String variableName);

    /**
     * 查询流程实例的变量历史
     * 
     * @param instanceId 流程实例ID
     * @return 变量历史记录
     */
    List<Map<String, Object>> getVariableHistory(Long instanceId);

    /**
     * 根据变量名搜索流程实例
     * 
     * @param variableName 变量名
     * @param variableValue 变量值
     * @return 匹配的流程实例ID列表
     */
    List<Long> searchInstancesByVariable(String variableName, Object variableValue);
}
