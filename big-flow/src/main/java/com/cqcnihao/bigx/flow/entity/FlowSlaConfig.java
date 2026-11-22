package com.cqcnihao.bigx.flow.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 流程 SLA 配置实体
 *
 * @author bigweb
 */
@Data
@Accessors(chain = true)
@TableName("flow_sla_config")
public class FlowSlaConfig implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type= IdType.AUTO)
    private Long id;

    /** 关联流程定义ID */
    private Long flowDefinitionId;

    /** 关联节点Key（为空表示全流程 SLA） */
    private String taskKey;

    /** SLA 名称 */
    private String slaName;

    /** 最大处理时长（小时） */
    private Integer maxHours;

    /** 预警提前时间（小时），在超时前 N 小时发出预警 */
    private Integer warnBeforeHours;

    /** 是否启用：0-禁用，1-启用 */
    private Integer enabled;

    /** 通知方式：逗号分隔，如 email,sms,wechat */
    private String notifyChannels;

    /** 通知接收人（用户ID列表，逗号分隔） */
    private String notifyUsers;

    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /** 更新时间 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}