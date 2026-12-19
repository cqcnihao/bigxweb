package com.cqcnihao.bigx.flowjet.core.support;

import org.flowable.bpmn.model.BpmnModel;
import org.flowable.bpmn.model.FlowElement;
import org.flowable.bpmn.model.SequenceFlow;

import java.util.Collections;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 排他网关审批变量注入。
 *
 * 只注入约定审批变量 approved / jetAction，不再扫描并覆盖流程里所有布尔条件变量，
 * 避免把 ${isVip == true} 这类业务变量错误改成审批结论。
 */
public final class JetGatewayVariables {

    /** 变量名 == / != 布尔字面量，变量在左侧：approved == true */
    private static final Pattern BOOL_COND_LEFT = Pattern.compile(
            "(?<![\\w.])([a-zA-Z_][a-zA-Z0-9_]*)\\s*(?:==|!=|\\beq\\b|\\bne\\b)\\s*(?:true|false)\\b",
            Pattern.CASE_INSENSITIVE);

    /** 布尔字面量在左侧：true == approved */
    private static final Pattern BOOL_COND_RIGHT = Pattern.compile(
            "\\b(?:true|false)\\s*(?:==|!=|\\beq\\b|\\bne\\b)\\s*([a-zA-Z_][a-zA-Z0-9_]*)(?![\\w.])",
            Pattern.CASE_INSENSITIVE);

    private JetGatewayVariables() {}

    /** 只注入约定审批变量；调用方传入的 approved/jetAction 一律以审批结论覆盖。 */
    public static void inject(Map<String, Object> vars, boolean pass, BpmnModel model) {
        vars.put("approved", pass);
        vars.put("jetAction", pass ? "APPROVE" : "REJECT");
    }

    /** 提取流程定义中所有连线布尔条件里出现的变量名。 */
    public static Set<String> conditionVarNames(BpmnModel model) {
        if (model == null || model.getMainProcess() == null) {
            return Collections.emptySet();
        }
        Set<String> names = new HashSet<>();
        for (FlowElement element : model.getMainProcess().getFlowElements()) {
            if (!(element instanceof SequenceFlow)) {
                continue;
            }
            String condition = ((SequenceFlow) element).getConditionExpression();
            if (condition == null || condition.isBlank()) {
                continue;
            }
            Matcher left = BOOL_COND_LEFT.matcher(condition);
            while (left.find()) {
                names.add(left.group(1));
            }
            Matcher right = BOOL_COND_RIGHT.matcher(condition);
            while (right.find()) {
                names.add(right.group(1));
            }
        }
        return names;
    }
}
