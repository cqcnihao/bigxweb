package com.cqcnihao.bigx.quartz.dto;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

@Data
public class TaskVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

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