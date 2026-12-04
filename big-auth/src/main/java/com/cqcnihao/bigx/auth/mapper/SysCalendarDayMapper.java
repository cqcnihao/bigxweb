package com.cqcnihao.bigx.auth.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cqcnihao.bigx.auth.entity.SysCalendarDay;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Mapper;

import java.time.LocalDate;

@Mapper
public interface SysCalendarDayMapper extends BaseMapper<SysCalendarDay> {

    /**
     * 基础日历批量写入（INSERT IGNORE 幂等：已标注节假日/调休的日期不被覆盖）。
     * 每次调用写入一个月（28-31 行），全年初始化分 12 次执行。
     */
    @Insert({
            "<script>",
            "INSERT IGNORE INTO sys_calendar_day",
            "  (region, calendar_date, year, month, day, week_day, day_type) VALUES",
            "<foreach collection='days' item='d' separator=','>",
            "  (#{d.region}, #{d.calendarDate}, #{d.year}, #{d.month}, #{d.day}, #{d.weekDay}, #{d.dayType})",
            "</foreach>",
            "</script>"
    })
    int insertIgnoreBatch(@Param("days") java.util.List<SysCalendarDay> days);

    /** 区间工作日统计（按地区）：工作日(1) + 调休上班(4) */
    @org.apache.ibatis.annotations.Select(
            "SELECT COUNT(*) FROM sys_calendar_day "
            + "WHERE region = #{region} AND calendar_date BETWEEN #{start} AND #{end} "
            + "AND day_type IN (1, 4)")
    long countWorkdays(@Param("region") String region,
                       @Param("start") LocalDate start, @Param("end") LocalDate end);

    /**
     * 一致性巡检：定义区间内 day_type 与定义期望不符的日历行。
     * 只核对类型期望（放假→3 / 调休→4），不核对 holiday_id 归属——
     * 重叠定义的行 holiday_id 只归属后写入者，按归属核对会对先写入定义误报。
     * 返回 Map：日历行字段 + match_holiday_id / match_holiday_type（匹配到的定义）。
     */
    @org.apache.ibatis.annotations.Select(
            "SELECT d.*, h.id AS match_holiday_id, h.holiday_type AS match_holiday_type, "
            + "       h.holiday_name AS match_holiday_name "
            + "FROM sys_calendar_day d "
            + "JOIN sys_holiday h ON d.region = h.region "
            + "  AND d.calendar_date BETWEEN h.start_date AND h.end_date "
            + "WHERE (h.holiday_type = 1 AND d.day_type <> 3) "
            + "   OR (h.holiday_type = 2 AND d.day_type <> 4) "
            + "ORDER BY d.region, d.calendar_date")
    java.util.List<java.util.Map<String, Object>> selectTypeMismatches();

    /** 一致性巡检：悬挂引用（holiday_id 指向已不存在的定义）及引用行数 */
    @org.apache.ibatis.annotations.Select(
            "SELECT holiday_id, COUNT(*) AS ref_count FROM sys_calendar_day "
            + "WHERE holiday_id IS NOT NULL GROUP BY holiday_id")
    java.util.List<java.util.Map<String, Object>> selectDanglingRefCandidates();
}
