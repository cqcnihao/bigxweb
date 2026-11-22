package com.cqcnihao.bigx.flow.entity;

import com.baomidou.mybatisplus.annotation.*;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 流程候选组实体
 * 
 * @author bigweb
 */
@Data
@EqualsAndHashCode(callSuper = false)
@Accessors(chain = true)
@TableName("flow_candidate_group")
@Schema(description = "流程候选组")
public class FlowCandidateGroup implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 主键ID
     */
    @TableId(value = "id", type= IdType.AUTO)
    @Schema(description = "主键ID", example = "1")
    private Long id;

    /**
     * 组编码（唯一）
     */
    @Schema(description = "组编码", example = "DEPT_MANAGER")
    private String groupCode;

    /**
     * 组名称
     */
    @Schema(description = "组名称", example = "部门经理组")
    private String groupName;

    /**
     * 组描述
     */
    @Schema(description = "组描述", example = "负责各部门审批的经理")
    private String description;

    /**
     * 状态：0-禁用，1-启用
     */
    @Schema(description = "状态", example = "1", allowableValues = {"0", "1"})
    private Integer status;

    /**
     * 创建人ID
     */
    @Schema(description = "创建人ID", example = "1001")
    private Long createBy;

    /**
     * 创建人姓名
     */
    @Schema(description = "创建人姓名", example = "张三")
    private String createByName;

    /**
     * 创建时间
     */
    @TableField(fill = FieldFill.INSERT)
    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    /**
     * 更新人ID
     */
    @Schema(description = "更新人ID", example = "1001")
    private Long updateBy;

    /**
     * 更新时间
     */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    @Schema(description = "更新时间")
    private LocalDateTime updateTime;

    /**
     * 备注
     */
    @Schema(description = "备注")
    private String remark;
}