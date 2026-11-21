package com.cqcnihao.bigx.quartz.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

@Data
public class TaskDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    @NotBlank(message = "任务名称不能为空")
    @Size(max = 128, message = "任务名称最长 128 字符")
    private String jobName;

    @Size(max = 64, message = "任务分组最长 64 字符")
    private String jobGroup;

    @NotBlank(message = "调用目标不能为空")
    @Size(max = 512, message = "调用目标最长 512 字符")
    private String invokeTarget;

    @NotBlank(message = "Cron 表达式不能为空")
    @Size(max = 128, message = "Cron 表达式最长 128 字符")
    private String cronExpression;

    @Size(max = 32, message = "错失执行策略最长 32 字符")
    private String misfirePolicy;

    private Integer concurrent;

    private Integer status;

    @Size(max = 512, message = "备注最长 512 字符")
    private String remark;
}