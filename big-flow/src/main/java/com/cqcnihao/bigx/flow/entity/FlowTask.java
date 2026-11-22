package com.cqcnihao.bigx.flow.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 流程任务实体
 * 
 * @author bigweb
 */
@Data
@Accessors(chain = true)
@TableName("flow_task")
public class FlowTask implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键ID */
    @TableId(type= IdType.AUTO)
    private Long id;

    /** 流程实例ID */
    private Long flowInstanceId;

    /** Flowable任务ID */
    private String taskId;

    /** 任务名称 */
    private String taskName;

    /** 任务Key */
    private String taskKey;

    /** 办理人 */
    private String assignee;

    /** 办理人姓名 */
    private String assigneeName;

    /** 候选用户（逗号分隔） */
    private String candidateUsers;

    /** 候选组（逗号分隔） */
    private String candidateGroups;

    /** 拾取时间 */
    private LocalDateTime claimTime;

    /** 开始时间 */
    private LocalDateTime startTime;

    /** 结束时间 */
    private LocalDateTime endTime;

    /** 任务耗时（毫秒） */
    private Long duration;

    /** 状态：0-已完成，1-待办理，2-已拾取，3-已转办 */
    private Integer status;

    /** 审批意见 */
    private String comment;

    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /** 更新时间 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /** 逻辑删除标识 */
    @TableLogic
    private Integer deleted;
}