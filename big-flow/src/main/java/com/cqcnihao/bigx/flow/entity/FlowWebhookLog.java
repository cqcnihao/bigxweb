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
 * Webhook触发日志实体
 * 
 * @author bigweb
 */
@Data
@EqualsAndHashCode(callSuper = false)
@Accessors(chain = true)
@TableName("flow_webhook_log")
@Schema(description = "Webhook触发日志")
public class FlowWebhookLog implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 主键ID
     */
    @TableId(value = "id", type= IdType.AUTO)
    @Schema(description = "主键ID")
    private Long id;

    /**
     * Webhook ID
     */
    @Schema(description = "Webhook ID")
    private Long webhookId;

    /**
     * 事件类型
     */
    @Schema(description = "事件类型", example = "process.start")
    private String eventType;

    /**
     * 请求数据（JSON）
     */
    @Schema(description = "请求数据")
    private String requestData;

    /**
     * 响应状态码
     */
    @Schema(description = "响应状态码", example = "200")
    private Integer responseCode;

    /**
     * 响应数据
     */
    @Schema(description = "响应数据")
    private String responseData;

    /**
     * 耗时（毫秒）
     */
    @Schema(description = "耗时（毫秒）", example = "150")
    private Long duration;

    /**
     * 状态（success/failed）
     */
    @Schema(description = "状态", example = "success")
    private String status;

    /**
     * 错误信息
     */
    @Schema(description = "错误信息")
    private String errorMessage;

    /**
     * 重试次数
     */
    @Schema(description = "重试次数", example = "0")
    private Integer retryCount;

    /**
     * 触发时间
     */
    @TableField(fill = FieldFill.INSERT)
    @Schema(description = "触发时间")
    private LocalDateTime triggerTime;

    /**
     * 备注
     */
    @Schema(description = "备注")
    private String remark;
}