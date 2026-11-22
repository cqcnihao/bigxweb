package com.cqcnihao.bigx.flow.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 流程实例实体
 * 
 * @author bigweb
 */
@Data
@Accessors(chain = true)
@TableName("flow_instance")
public class FlowInstance implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键ID */
    @TableId(type= IdType.AUTO)
    private Long id;

    /** 流程定义ID */
    private Long flowDefinitionId;

    /** Flowable流程实例ID */
    private String processInstanceId;

    /** 业务主键 */
    private String businessKey;

    /** 流程标题 */
    private String title;

    /** 发起人ID */
    private Long startUserId;

    /** 发起人姓名 */
    private String startUserName;

    /** 开始时间 */
    private LocalDateTime startTime;

    /** 结束时间 */
    private LocalDateTime endTime;

    /** 流程耗时（毫秒） */
    private Long duration;

    /** 状态：0-已完成，1-进行中，2-已挂起，3-已终止 */
    private Integer status;

    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /** 更新时间 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /** 逻辑删除标识 */
    @TableLogic
    private Integer deleted;

    /** 归档标识：0-未归档，1-已归档 */
    private Integer archived;
}