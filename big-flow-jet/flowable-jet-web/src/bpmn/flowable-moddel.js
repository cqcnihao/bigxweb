/**
 * 让 bpmn-js 识别并原样回写 Flowable 扩展属性（flowable:assignee 等）。
 * 不注册该描述符时，bpmn-moddle 会把扩展属性放进 $attrs，属性面板难以双向绑定。
 */
export const flowableModdleDescriptor = {
  name: 'Flowable',
  uri: 'http://flowable.org/bpmn',
  prefix: 'flowable',
  xml: {
    tagAlias: 'lowerCase'
  },
  types: [
    {
      name: 'Assignable',
      extends: ['bpmn:UserTask'],
      properties: [
        { name: 'assignee', isAttr: true, type: 'String' },
        { name: 'candidateUsers', isAttr: true, type: 'String' },
        { name: 'candidateGroups', isAttr: true, type: 'String' },
        { name: 'formKey', isAttr: true, type: 'String' }
      ]
    }
  ]
}

export function starterBpmnXml(modelKey) {
  return `<?xml version="1.0" encoding="UTF-8"?>
<bpmn:definitions xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
                  xmlns:bpmn="http://www.omg.org/spec/BPMN/20100524/MODEL"
                  xmlns:bpmndi="http://www.omg.org/spec/BPMN/20100524/DI"
                  xmlns:dc="http://www.omg.org/spec/DD/20100524/DC"
                  xmlns:di="http://www.omg.org/spec/DD/20100524/DI"
                  xmlns:flowable="http://flowable.org/bpmn"
                  id="Definitions_${modelKey}"
                  targetNamespace="http://flowable.org/bpmn">
  <bpmn:process id="${modelKey}" name="新建审批流程" isExecutable="true">
    <bpmn:startEvent id="startEvent" name="发起申请"/>
    <bpmn:sequenceFlow id="flow1" sourceRef="startEvent" targetRef="approveTask"/>
    <bpmn:userTask id="approveTask" name="部门审批" flowable:assignee="smokeUser"/>
    <bpmn:sequenceFlow id="flow2" sourceRef="approveTask" targetRef="endEvent"/>
    <bpmn:endEvent id="endEvent" name="审批结束"/>
  </bpmn:process>
  <bpmndi:BPMNDiagram id="BPMNDiagram_1">
    <bpmndi:BPMNPlane id="BPMNPlane_1" bpmnElement="${modelKey}">
      <bpmndi:BPMNShape id="startEvent_di" bpmnElement="startEvent">
        <dc:Bounds x="160" y="182" width="36" height="36"/>
        <bpmndi:BPMNLabel><dc:Bounds x="148" y="225" width="60" height="16"/></bpmndi:BPMNLabel>
      </bpmndi:BPMNShape>
      <bpmndi:BPMNShape id="approveTask_di" bpmnElement="approveTask">
        <dc:Bounds x="270" y="160" width="110" height="80"/>
      </bpmndi:BPMNShape>
      <bpmndi:BPMNShape id="endEvent_di" bpmnElement="endEvent">
        <dc:Bounds x="440" y="182" width="36" height="36"/>
        <bpmndi:BPMNLabel><dc:Bounds x="428" y="225" width="60" height="16"/></bpmndi:BPMNLabel>
      </bpmndi:BPMNShape>
      <bpmndi:BPMNEdge id="flow1_di" bpmnElement="flow1">
        <di:waypoint x="196" y="200"/><di:waypoint x="270" y="200"/>
      </bpmndi:BPMNEdge>
      <bpmndi:BPMNEdge id="flow2_di" bpmnElement="flow2">
        <di:waypoint x="380" y="200"/><di:waypoint x="440" y="200"/>
      </bpmndi:BPMNEdge>
    </bpmndi:BPMNPlane>
  </bpmndi:BPMNDiagram>
</bpmn:definitions>`
}
