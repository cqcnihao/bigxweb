package com.cqcnihao.bigx.flow.vo;

import lombok.Data;
import lombok.experimental.Accessors;

import java.util.List;

/**
 * 流程图可视化视图对象
 * 
 * @author bigweb
 */
@Data
@Accessors(chain = true)
public class ProcessDiagramVO {

    /** 流程定义ID */
    private Long flowDefinitionId;

    /** 流程名称 */
    private String flowName;

    /** 流程编码 */
    private String flowCode;

    /** BPMN XML内容 */
    private String bpmnXml;

    /** 当前活动的节点ID列表（高亮用） */
    private List<String> activeNodeIds;

    /** 已完成的节点ID列表 */
    private List<String> completedNodeIds;

    /** 当前活动节点信息 */
    private List<ActiveNode> activeNodes;

    /**
     * 活动节点信息
     */
    @Data
    @Accessors(chain = true)
    public static class ActiveNode {
        /** 节点ID */
        private String nodeId;
        /** 节点名称 */
        private String nodeName;
        /** 节点类型 */
        private String nodeType;
        /** 当前办理人 */
        private String assignee;
        /** 候选用户 */
        private String candidateUsers;
        /** 候选组 */
        private String candidateGroups;
    }
}
