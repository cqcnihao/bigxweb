package com.cqcnihao.bigx.auth.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 系统日历日明细表 —— 全年逐日物化，业务判定（工作日扣减/SLA/审批超时）只查此表。
 * <p>
 * day_type 优先级：4-调休上班 &gt; 3-节假日 &gt; 2-周末 &gt; 1-工作日。
 */
@Data
@TableName("sys_calendar_day")
public class SysCalendarDay implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 工作日 */
    public static final int TYPE_WORKDAY = 1;
    /** 周末 */
    public static final int TYPE_WEEKEND = 2;
    /** 节假日 */
    public static final int TYPE_HOLIDAY = 3;
    /** 调休上班 */
    public static final int TYPE_ADJUSTED_WORKDAY = 4;

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 地区编码（与 sys_holiday.region 对应，唯一键 region+calendar_date） */
    private String region;

    private LocalDate calendarDate;

    private Integer year;

    private Integer month;

    private Integer day;

    /** 1-周一 … 7-周日 */
    private Integer weekDay;

    /** 1-工作日 2-周末 3-节假日 4-调休上班 */
    private Integer dayType;

    /** 来源节假日定义 id（自然日/周末为 NULL） */
    private Long holidayId;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
