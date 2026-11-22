package com.cqcnihao.bigx.flow.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 流程操作日志实体
 *
 * @author bigweb
 */
@Data
@Accessors(chain = true)
@TableName("flow_operation_log")
public class FlowOperationLog implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type= IdType.AUTO)
    private Long id;

    /**
     * 操作人 ID
     */
    private String operatorId;

    /**
     * 操作人名称
     */
    private String operatorName;

    /**
     * 操作模块
     */
    private String module;

    /**
     * 操作类型（approve, reject, transfer, start, terminate 等）
     */
    private String type;

    /**
     * 操作描述
     */
    private String description;

    /**
     * 请求URI
     */
    private String requestUri;

    /**
     * 请求方法（GET/POST/PUT/DELETE）
     */
    private String requestMethod;

    /**
     * 客户端IP
     */
    private String clientIp;

    /**
     * 请求参数
     */
    private String requestParams;

    /**
     * 操作状态（success/fail）
     */
    private String status;

    /**
     * 错误信息
     */
    private String errorMsg;

    /**
     * 操作耗时（毫秒）
     */
    private Long duration;

    /**
     * 操作时间
     */
    private LocalDateTime operateTime;

    /**
     * 创建时间
     */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}