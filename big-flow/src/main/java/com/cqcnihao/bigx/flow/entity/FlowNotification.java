package com.cqcnihao.bigx.flow.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 流程通知记录实体（消息中心）
 * <p>
 * 持久化所有发送过的通知，支持离线用户查看历史消息。
 *
 * @author bigweb
 */
@Data
@Accessors(chain = true)
@TableName("flow_notification")
public class FlowNotification implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type= IdType.AUTO)
    private Long id;

    /** 接收人用户ID */
    private String receiverUserId;

    /** 通知标题 */
    private String title;

    /** 通知内容 */
    private String content;

    /** 通知类型：timeout/urge/cc/approval/sla/system */
    private String type;

    /** 关联流程实例ID（可为空） */
    private Long flowInstanceId;

    /** 关联任务ID（可为空） */
    private String taskId;

    /** 跳转链接（前端路由） */
    private String link;

    /** 是否已读：0-未读，1-已读 */
    private Integer readStatus;

    /** 发送时间 */
    private LocalDateTime sendTime;

    /** 创建时间 */
    private LocalDateTime createTime;
}