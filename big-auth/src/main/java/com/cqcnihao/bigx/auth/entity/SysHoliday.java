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
 * 节假日定义表。
 * <p>
 * 两种记录类型：
 * <ul>
 *   <li>holidayType=1 法定放假区间（如春节 [2-10, 2-17]）→ 日历日置为「节假日」；</li>
 *   <li>holidayType=2 调休上班区间（如春节前周末上班 [1-26, 1-26]）→ 日历日置为「调休上班」。</li>
 * </ul>
 * 保存/删除时同步刷新 {@link SysCalendarDay} 的 day_type，业务侧只查日历明细表。
 */
@Data
@TableName("sys_holiday")
public class SysHoliday implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 法定放假 */
    public static final int TYPE_HOLIDAY = 1;
    /** 调休上班 */
    public static final int TYPE_WORKDAY = 2;
    /** 节日类别：国家法定 */
    public static final int KIND_NATIONAL = 1;
    /** 节日类别：部分公民放假（妇女节/青年节/儿童节/建军节） */
    public static final int KIND_PARTIAL = 2;
    /** 节日类别：地方性/企业福利假 */
    public static final int KIND_LOCAL = 3;

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 地区编码（CN 全国；预留 CN-HK/US 等多地区日历扩展） */
    private String region;

    /** 地区参考时区（IANA，如 Asia/Shanghai），供业务侧日期边界换算 */
    private String timezone;

    private String holidayName;

    /** 1-法定放假 2-调休上班 */
    private Integer holidayType;

    /** 节日类别 1-国家法定 2-部分公民 3-地方/企业（信息维度，不影响 day_type 判定） */
    private Integer holidayKind;

    private LocalDate startDate;

    private LocalDate endDate;

    private Integer year;

    private String remark;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
