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
 * Webhook配置实体
 * 
 * @author bigweb
 */
@Data
@EqualsAndHashCode(callSuper = false)
@Accessors(chain = true)
@TableName("flow_webhook")
@Schema(description = "Webhook配置")
public class FlowWebhook implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 主键ID
     */
    @TableId(value = "id", type= IdType.AUTO)
    @Schema(description = "主键ID", example = "1")
    private Long id;

    /**
     * Webhook名称
     */
    @Schema(description = "Webhook名称", example = "ERP系统集成")
    private String name;

    /**
     * Webhook URL
     */
    @Schema(description = "Webhook URL", example = "https://api.example.com/webhook")
    private String url;

    /**
     * 事件类型（逗号分隔）
     * 支持：process.start, process.end, task.create, task.complete, approval.approve, approval.reject
     */
    @Schema(description = "事件类型", example = "process.start,task.complete")
    private String events;

    /**
     * 请求方法（GET/POST/PUT）
     */
    @Schema(description = "请求方法", example = "POST")
    private String method;

    /**
     * 认证类型（none/basic/bearer/custom）
     */
    @Schema(description = "认证类型", example = "bearer")
    private String authType;

    /**
     * 认证凭据（加密存储）
     */
    @Schema(description = "认证凭据", hidden = true)
    private String authCredentials;

    /**
     * 自定义请求头（JSON格式）
     */
    @Schema(description = "自定义请求头", example = "{\"X-Custom-Header\":\"value\"}")
    private String headers;

    /**
     * 超时时间（秒）
     */
    @Schema(description = "超时时间", example = "30")
    private Integer timeout;

    /**
     * 重试次数
     */
    @Schema(description = "重试次数", example = "3")
    private Integer retryCount;

    /**
     * 状态（1-启用，0-禁用）
     */
    @Schema(description = "状态", example = "1")
    private Integer status;

    /**
     * 描述
     */
    @Schema(description = "描述", example = "当流程启动时通知ERP系统")
    private String description;

    /**
     * 创建人ID
     */
    @TableField(fill = FieldFill.INSERT)
    @Schema(description = "创建人ID")
    private Long createBy;

    /**
     * 创建人姓名
     */
    @Schema(description = "创建人姓名")
    private String createByName;

    /**
     * 创建时间
     */
    @TableField(fill = FieldFill.INSERT)
    @Schema(description = "创建时间")
    private LocalDateTime createTime;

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