package com.cqcnihao.bigx.quartz.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

@Data
@TableName("scheduled_tasks")
public class ScheduledTask implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    private String jobName;

    private String jobGroup;

    private String invokeTarget;

    private String cronExpression;

    private String misfirePolicy;

    private Integer concurrent;

    private Integer status;

    private String remark;

    private LocalDateTime lastRunTime;

    private LocalDateTime nextRunTime;

    private Long createBy;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}