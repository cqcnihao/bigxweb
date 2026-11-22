package com.cqcnihao.bigx.flow.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 审批意见模板实体
 *
 * @author bigweb
 */
@Data
@Accessors(chain = true)
@TableName("flow_approval_template")
public class FlowApprovalTemplate implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type= IdType.AUTO)
    private Long id;

    /** 模板名称 */
    private String templateName;

    /** 模板内容 */
    private String content;

    /** 模板分类：common-通用, approve-同意, reject-拒绝, transfer-转办 */
    private String category;

    /** 适用节点Key（为空表示通用） */
    private String taskKey;

    /** 排序号 */
    private Integer sortOrder;

    /** 创建人ID */
    private Long createBy;

    /** 创建人姓名 */
    private String createByName;

    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /** 更新时间 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /** 逻辑删除 */
    @TableLogic
    private Integer deleted;
}