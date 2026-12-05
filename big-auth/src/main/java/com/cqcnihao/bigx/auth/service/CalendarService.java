package com.cqcnihao.bigx.auth.service;

import com.cqcnihao.bigx.auth.dto.HolidayDTO;
import com.cqcnihao.bigx.auth.entity.SysCalendarDay;
import com.cqcnihao.bigx.auth.entity.SysHoliday;

import java.time.LocalDate;
import java.util.List;

/**
 * 系统日历与节假日服务。
 * <p>
 * 业务侧（请假扣减、工单 SLA、审批超时计算）统一走 {@link #checkDate(LocalDate)}
 * 与 {@link #countWorkdays(LocalDate, LocalDate)}，不需要理解节假日定义表。
 */
public interface CalendarService {

    /** 默认地区编码 */
    String DEFAULT_REGION = "CN";

    /** 支持的年份范围下限（防 LocalDate 异常值与自动初始化灌数据） */
    int MIN_YEAR = 2000;

    /** 支持的年份范围上限 */
    int MAX_YEAR = 2100;

    /** 初始化某年基础日历（周一~周五工作日，周六日周末）。INSERT IGNORE 幂等，不覆盖已标注日期（默认地区 CN） */
    void initYear(int year);

    /** 按地区初始化某年基础日历（INSERT IGNORE 幂等，不覆盖已标注日期） */
    void initYear(String region, int year);

    /** 新增节假日/调休并刷新日历明细（region/timezone 取 DTO，为空默认 CN） */
    SysHoliday createHoliday(HolidayDTO dto);

    /** 修改节假日/调休定义：旧区间重置为基础类型，新区间按新定义重新标注 */
    SysHoliday updateHoliday(Long id, HolidayDTO dto);

    /** 删除节假日/调休并将区间日历日重置为按星期的基础类型 */
    void deleteHoliday(Long id);

    /** 按年份列出节假日/调休定义（默认地区 CN） */
    List<SysHoliday> listHolidays(int year);

    /** 按地区+年份列出节假日/调休定义（年度生效语义：区间与该年有交集） */
    List<SysHoliday> listHolidays(String region, int year);

    /** 一致性巡检：悬挂 holiday_id 引用 + 定义区间内 day_type 与期望不符 */
    com.cqcnihao.bigx.auth.dto.CalendarConsistencyVO consistency();

    /** 月视图：该月逐日明细（默认地区 CN，未初始化自动生成当年基础日历） */
    List<SysCalendarDay> monthView(int year, int month);

    /** 月视图：按地区（未初始化自动生成当年基础日历） */
    List<SysCalendarDay> monthView(String region, int year, int month);

    /** 单日类型判定（默认地区 CN） */
    SysCalendarDay checkDate(LocalDate date);

    /** 单日类型判定：按地区 */
    SysCalendarDay checkDate(String region, LocalDate date);

    /** 区间工作日数量（默认地区 CN，工作日 + 调休上班） */
    long countWorkdays(LocalDate start, LocalDate end);

    /** 区间工作日数量：按地区 */
    long countWorkdays(String region, LocalDate start, LocalDate end);
}
