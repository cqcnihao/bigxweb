package com.cqcnihao.bigx.flow.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 流程审批记录实体
 * 
 * @author bigweb
 */
@Data
@Accessors(chain = true)
@TableName("flow_approval")
public class FlowApproval implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键ID */
    @TableId(type= IdType.AUTO)
    private Long id;

    /** 流程任务ID */
    private Long flowTaskId;

    /** 流程实例ID */
    private Long flowInstanceId;

    /** 任务名称 */
    private String taskName;

    /** 办理人 */
    private String assignee;

    /** 办理人姓名 */
    private String assigneeName;

    /** 操作：approve-同意，reject-拒绝，transfer-转办，delegate-委派 */
    private String action;

    /** 审批意见 */
    private String comment;

    /** 附件路径（逗号分隔） */
    private String attachment;

    /** 审批时间 */
    private LocalDateTime approvalTime;

    /** 审批耗时（毫秒） */
    private Long duration;

    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}