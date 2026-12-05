package com.cqcnihao.bigx.auth.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.cqcnihao.bigx.auth.dto.HolidayDTO;
import com.cqcnihao.bigx.auth.entity.SysCalendarDay;
import com.cqcnihao.bigx.auth.entity.SysHoliday;
import com.cqcnihao.bigx.auth.mapper.SysCalendarDayMapper;
import com.cqcnihao.bigx.auth.mapper.SysHolidayMapper;
import com.cqcnihao.bigx.auth.service.CalendarService;
import com.cqcnihao.bigx.core.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * 系统日历与节假日实现。
 * <p>
 * 数据流：sys_holiday（定义，管理入口）→ 刷新 sys_calendar_day（物化，业务判定入口）。
 * 关键约束：
 * <ul>
 *   <li>day_type 优先级 4-调休上班 &gt; 3-节假日 &gt; 2-周末 &gt; 1-工作日，
 *       保存定义时直接覆盖区间日历日，删除时按星期重算回基础类型；</li>
 *   <li>initYear 采用 INSERT IGNORE：重复初始化不覆盖已有节假日标注；</li>
 *   <li>查询侧（月视图/判日/工作日统计）遇到无数据年份自动初始化，业务方零感知。</li>
 * </ul>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CalendarServiceImpl implements CalendarService {

    /** 默认地区编码（多地区日历预留维度，存量数据与调用方默认 CN） */
    public static final String DEFAULT_REGION = "CN";
    /** 默认地区参考时区（IANA） */
    public static final String DEFAULT_TIMEZONE = "Asia/Shanghai";
    /** 定义/统计区间跨度上限（天）：防误操作与恶意大区间灌数据（自动初始化按天逐行） */
    public static final int MAX_RANGE_DAYS = 400;
    /** 地区编码格式：大写字母/数字/下划线/连字符，1-16 位（入库前拒绝脏编码） */
    private static final java.util.regex.Pattern REGION_PATTERN = java.util.regex.Pattern.compile("^[A-Z0-9_-]{1,16}$");

    private final SysHolidayMapper holidayMapper;
    private final SysCalendarDayMapper calendarDayMapper;

    @Override
    public void initYear(int year) {
        initYear(DEFAULT_REGION, year);
    }

    @Override
    public void initYear(String region, int year) {
        LocalDate first = LocalDate.of(year, 1, 1);
        LocalDate last = LocalDate.of(year, 12, 31);
        for (LocalDate monthStart = first; !monthStart.isAfter(last); monthStart = monthStart.plusMonths(1)) {
            LocalDate monthEnd = monthStart.plusMonths(1).minusDays(1);
            if (monthEnd.isAfter(last)) {
                monthEnd = last;
            }
            List<SysCalendarDay> days = new ArrayList<>();
            for (LocalDate d = monthStart; !d.isAfter(monthEnd); d = d.plusDays(1)) {
                days.add(basicDay(region, d));
            }
            calendarDayMapper.insertIgnoreBatch(days);
        }
        log.info("日历基础初始化完成: region={}, year={}", region, year);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SysHoliday createHoliday(HolidayDTO dto) {
        LocalDate start = dto.getStartDate();
        LocalDate end = dto.getEndDate() != null ? dto.getEndDate() : start;
        if (end.isBefore(start)) {
            throw new BusinessException("400", "结束日期不能早于起始日期");
        }
        if (dto.getHolidayType() == null
                || (dto.getHolidayType() != SysHoliday.TYPE_HOLIDAY
                    && dto.getHolidayType() != SysHoliday.TYPE_WORKDAY)) {
            throw new BusinessException("400", "节假日类型必须为 1-法定放假 或 2-调休上班");
        }
        requireRangeLimit(start, end);
        requireNotDuplicate(normalizeRegion(dto.getRegion()), dto.getHolidayName(), start, end, null);

        SysHoliday entity = new SysHoliday();
        entity.setRegion(normalizeRegion(dto.getRegion()));
        entity.setTimezone(normalizeTimezone(dto.getTimezone()));
        entity.setHolidayName(dto.getHolidayName());
        entity.setHolidayType(dto.getHolidayType());
        entity.setHolidayKind(normalizeKind(dto.getHolidayKind()));
        entity.setStartDate(start);
        entity.setEndDate(end);
        entity.setYear(start.getYear());
        entity.setRemark(dto.getRemark());
        holidayMapper.insert(entity);

        int targetType = dto.getHolidayType() == SysHoliday.TYPE_HOLIDAY
                ? SysCalendarDay.TYPE_HOLIDAY : SysCalendarDay.TYPE_ADJUSTED_WORKDAY;
        // 涉及年份先一次性确保初始化（避免逐日 COUNT 冗余查询），再逐日标注
        for (int y = start.getYear(); y <= end.getYear(); y++) {
            ensureYearInitialized(entity.getRegion(), y);
        }
        for (LocalDate d = start; !d.isAfter(end); d = d.plusDays(1)) {
            updateDayType(entity.getRegion(), d, targetType, entity.getId());
        }
        log.info("节假日定义保存: name={}, type={}, range={}~{}",
                entity.getHolidayName(), entity.getHolidayType(), start, end);
        return entity;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SysHoliday updateHoliday(Long id, HolidayDTO dto) {
        if (dto.getHolidayType() == null
                || (dto.getHolidayType() != SysHoliday.TYPE_HOLIDAY
                    && dto.getHolidayType() != SysHoliday.TYPE_WORKDAY)) {
            throw new BusinessException("400", "节假日类型必须为 1-法定放假 或 2-调休上班");
        }
        SysHoliday old = holidayMapper.selectById(id);
        if (old == null) {
            throw new BusinessException("404", "节假日定义不存在");
        }
        LocalDate start = dto.getStartDate();
        LocalDate end = dto.getEndDate() != null ? dto.getEndDate() : start;
        if (end.isBefore(start)) {
            throw new BusinessException("400", "结束日期不能早于起始日期");
        }
        requireRangeLimit(start, end);
        requireNotDuplicate(normalizeRegion(dto.getRegion()), dto.getHolidayName(), start, end, id);

        // 旧区间（旧地区）重置（可能交还给其他覆盖定义），再按新定义标注新区间
        String oldRegion = old.getRegion() != null ? old.getRegion() : DEFAULT_REGION;
        for (LocalDate d = old.getStartDate(); !d.isAfter(old.getEndDate()); d = d.plusDays(1)) {
            resetToBasicType(oldRegion, d, id);
        }
        old.setRegion(normalizeRegion(dto.getRegion()));
        if (dto.getTimezone() != null && !dto.getTimezone().isBlank()) {
            old.setTimezone(dto.getTimezone());
        }
        old.setHolidayName(dto.getHolidayName());
        old.setHolidayType(dto.getHolidayType());
        old.setHolidayKind(normalizeKind(dto.getHolidayKind()));
        old.setStartDate(start);
        old.setEndDate(end);
        old.setYear(start.getYear());
        old.setRemark(dto.getRemark());
        holidayMapper.updateById(old);

        int targetType = dto.getHolidayType() == SysHoliday.TYPE_HOLIDAY
                ? SysCalendarDay.TYPE_HOLIDAY : SysCalendarDay.TYPE_ADJUSTED_WORKDAY;
        for (int y = start.getYear(); y <= end.getYear(); y++) {
            ensureYearInitialized(old.getRegion(), y);
        }
        for (LocalDate d = start; !d.isAfter(end); d = d.plusDays(1)) {
            updateDayType(old.getRegion(), d, targetType, id);
        }
        log.info("节假日定义修改: id={}, name={}, type={}, range={}~{}",
                id, old.getHolidayName(), old.getHolidayType(), start, end);
        return old;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteHoliday(Long id) {
        SysHoliday holiday = holidayMapper.selectById(id);
        if (holiday == null) {
            throw new BusinessException("404", "节假日定义不存在");
        }
        // 区间日历日重置（交还给仍覆盖的其他定义，否则恢复基础类型），再删定义
        String region = holiday.getRegion() != null ? holiday.getRegion() : DEFAULT_REGION;
        for (LocalDate d = holiday.getStartDate(); !d.isAfter(holiday.getEndDate()); d = d.plusDays(1)) {
            resetToBasicType(region, d, id);
        }
        holidayMapper.deleteById(id);
        log.info("节假日定义删除并重置日历: id={}, name={}, region={}", id, holiday.getHolidayName(), region);
    }

    @Override
    public List<SysHoliday> listHolidays(int year) {
        return listHolidays(DEFAULT_REGION, year);
    }

    @Override
    public List<SysHoliday> listHolidays(String region, int year) {
        // 「年度生效」语义：区间与该年有交集即列出（而非按归属 year 列过滤）——
        // 跨年定义（如 12-30~1-2，归属起始年）在次年列表/月视图名称反查中可见
        return holidayMapper.selectList(new LambdaQueryWrapper<SysHoliday>()
                .eq(SysHoliday::getRegion, normalizeRegion(region))
                .le(SysHoliday::getStartDate, LocalDate.of(year, 12, 31))
                .ge(SysHoliday::getEndDate, LocalDate.of(year, 1, 1))
                .orderByAsc(SysHoliday::getStartDate));
    }

    @Override
    public com.cqcnihao.bigx.auth.dto.CalendarConsistencyVO consistency() {
        com.cqcnihao.bigx.auth.dto.CalendarConsistencyVO report = new com.cqcnihao.bigx.auth.dto.CalendarConsistencyVO();

        // 1. 悬挂引用：日历行 holiday_id 指向已不存在的定义
        java.util.Set<Long> definedIds = holidayMapper.selectList(new LambdaQueryWrapper<SysHoliday>()
                        .select(SysHoliday::getId))
                .stream().map(SysHoliday::getId).collect(java.util.stream.Collectors.toSet());
        for (java.util.Map<String, Object> row : calendarDayMapper.selectDanglingRefCandidates()) {
            Long holidayId = ((Number) row.get("holiday_id")).longValue();
            if (!definedIds.contains(holidayId)) {
                com.cqcnihao.bigx.auth.dto.CalendarConsistencyVO.DanglingRef item =
                        new com.cqcnihao.bigx.auth.dto.CalendarConsistencyVO.DanglingRef();
                item.setHolidayId(holidayId);
                item.setRefCount(((Number) row.get("ref_count")).longValue());
                report.getDanglingRefs().add(item);
            }
        }

        // 2. 类型不符：定义区间内 day_type 与期望不一致（期望类型/名称由 JOIN 直接带出）
        for (java.util.Map<String, Object> row : calendarDayMapper.selectTypeMismatches()) {
            com.cqcnihao.bigx.auth.dto.CalendarConsistencyVO.TypeMismatch item =
                    new com.cqcnihao.bigx.auth.dto.CalendarConsistencyVO.TypeMismatch();
            item.setRegion((String) row.get("region"));
            item.setCalendarDate(((java.sql.Date) row.get("calendar_date")).toLocalDate());
            item.setDayType(((Number) row.get("day_type")).intValue());
            // 定义放假(1)期望日历 3；定义调休(2)期望日历 4，与 Mapper SQL 的过滤条件一致
            item.setExpectedType(((Number) row.get("match_holiday_type")).intValue() == SysHoliday.TYPE_HOLIDAY
                    ? SysCalendarDay.TYPE_HOLIDAY : SysCalendarDay.TYPE_ADJUSTED_WORKDAY);
            Long matchId = ((Number) row.get("match_holiday_id")).longValue();
            item.setHolidayId(matchId);
            item.setHolidayName((String) row.get("match_holiday_name"));
            report.getTypeMismatches().add(item);
        }
        log.info("日历一致性巡检: 悬挂引用={} 类型不符={}", report.getDanglingRefs().size(), report.getTypeMismatches().size());
        return report;
    }

    @Override
    public List<SysCalendarDay> monthView(int year, int month) {
        return monthView(DEFAULT_REGION, year, month);
    }

    @Override
    public List<SysCalendarDay> monthView(String region, int year, int month) {
        ensureYearInitialized(region, year);
        return calendarDayMapper.selectList(new LambdaQueryWrapper<SysCalendarDay>()
                .eq(SysCalendarDay::getRegion, normalizeRegion(region))
                .eq(SysCalendarDay::getYear, year)
                .eq(SysCalendarDay::getMonth, month)
                .orderByAsc(SysCalendarDay::getCalendarDate));
    }

    @Override
    public SysCalendarDay checkDate(LocalDate date) {
        return checkDate(DEFAULT_REGION, date);
    }

    @Override
    public SysCalendarDay checkDate(String region, LocalDate date) {
        ensureYearInitialized(region, date.getYear());
        SysCalendarDay day = calendarDayMapper.selectOne(new LambdaQueryWrapper<SysCalendarDay>()
                .eq(SysCalendarDay::getRegion, normalizeRegion(region))
                .eq(SysCalendarDay::getCalendarDate, date));
        if (day == null) {
            // 跨年区间中目标年份未初始化的兜底（ensureYear 已覆盖同年，此处防御性返回基础判定）
            return basicDay(region, date);
        }
        return day;
    }

    @Override
    public long countWorkdays(LocalDate start, LocalDate end) {
        return countWorkdays(DEFAULT_REGION, start, end);
    }

    @Override
    public long countWorkdays(String region, LocalDate start, LocalDate end) {
        if (end.isBefore(start)) {
            throw new BusinessException("400", "结束日期不能早于起始日期");
        }
        requireRangeLimit(start, end);
        // 跨年区间先确保各年日历存在
        for (int y = start.getYear(); y <= end.getYear(); y++) {
            ensureYearInitialized(region, y);
        }
        return calendarDayMapper.countWorkdays(normalizeRegion(region), start, end);
    }

    // ------------------------------------------------------------------
    // 内部方法
    // ------------------------------------------------------------------

    /** 地区编码归一：空取默认 CN，统一大写去空白；格式非法拒绝（防任意字符串入库） */
    private String normalizeRegion(String region) {
        if (region == null || region.isBlank()) {
            return DEFAULT_REGION;
        }
        String normalized = region.trim().toUpperCase();
        if (!REGION_PATTERN.matcher(normalized).matches()) {
            throw new BusinessException("400", "地区编码必须为 1-16 位大写字母/数字/下划线/连字符: " + region);
        }
        return normalized;
    }

    /** 时区合法性校验：空取默认；非 IANA 格式拒绝（入库时拦截，避免使用时才炸） */
    private String normalizeTimezone(String timezone) {
        if (timezone == null || timezone.isBlank()) {
            return DEFAULT_TIMEZONE;
        }
        try {
            java.time.ZoneId.of(timezone.trim());
            return timezone.trim();
        } catch (Exception e) {
            throw new BusinessException("400", "时区必须为合法 IANA 标识（如 Asia/Shanghai）: " + timezone);
        }
    }

    /** 节日类别归一：空取默认国家法定，非法值拒绝（1-国家法定 2-部分公民 3-地方/企业） */
    private Integer normalizeKind(Integer kind) {
        if (kind == null) {
            return SysHoliday.KIND_NATIONAL;
        }
        if (kind != SysHoliday.KIND_NATIONAL && kind != SysHoliday.KIND_PARTIAL && kind != SysHoliday.KIND_LOCAL) {
            throw new BusinessException("400", "节日类别必须为 1-国家法定 2-部分公民 3-地方/企业");
        }
        return kind;
    }

    /** 防重复提交：同地区+同名称+同区间已存在则拒绝（网络重试/双击/接口重放防重，update 排除自身） */
    private void requireNotDuplicate(String region, String name, LocalDate start, LocalDate end, Long excludeId) {
        LambdaQueryWrapper<SysHoliday> dup = new LambdaQueryWrapper<SysHoliday>()
                .eq(SysHoliday::getRegion, region)
                .eq(SysHoliday::getHolidayName, name)
                .eq(SysHoliday::getStartDate, start)
                .eq(SysHoliday::getEndDate, end)
                .last("LIMIT 1");
        if (excludeId != null) {
            dup.ne(SysHoliday::getId, excludeId);
        }
        if (holidayMapper.selectOne(dup) != null) {
            throw new BusinessException("400", "相同名称与日期区间的定义已存在: " + name + "（" + start + "~" + end + "）");
        }
    }

    /** 区间跨度上限 + 年份边界校验：长区间/越界年份会触发逐日标注/自动初始化，防止慢查询与表膨胀。
     *  下沉到 Service 层——create/update/countWorkdays 全部经此（此前仅查询端点有年份校验，
     *  定义端点 startDate=2999 可绕过边界触发整年灌数据） */
    private void requireRangeLimit(LocalDate start, LocalDate end) {
        if (start.getYear() < CalendarService.MIN_YEAR || end.getYear() > CalendarService.MAX_YEAR) {
            throw new BusinessException("400", "日期年份超出支持范围（"
                    + CalendarService.MIN_YEAR + "-" + CalendarService.MAX_YEAR + "）");
        }
        if (start.plusDays(MAX_RANGE_DAYS).isBefore(end)) {
            throw new BusinessException("400", "日期区间不能超过 " + MAX_RANGE_DAYS + " 天");
        }
    }

    /** 地区年份无日历数据时自动初始化（业务方零感知） */
    private void ensureYearInitialized(String region, int year) {
        Long count = calendarDayMapper.selectCount(new LambdaQueryWrapper<SysCalendarDay>()
                .eq(SysCalendarDay::getRegion, normalizeRegion(region))
                .eq(SysCalendarDay::getYear, year));
        if (count == null || count == 0) {
            initYear(region, year);
        }
    }

    /** 按星期生成基础日历日：周一~周五工作日，周六日周末 */
    private SysCalendarDay basicDay(String region, LocalDate date) {
        SysCalendarDay day = new SysCalendarDay();
        day.setRegion(normalizeRegion(region));
        day.setCalendarDate(date);
        day.setYear(date.getYear());
        day.setMonth(date.getMonthValue());
        day.setDay(date.getDayOfMonth());
        day.setWeekDay(date.getDayOfWeek().getValue()); // DayOfWeek 1=周一…7=周日，与列注释一致
        day.setDayType(date.getDayOfWeek() == DayOfWeek.SATURDAY
                || date.getDayOfWeek() == DayOfWeek.SUNDAY
                ? SysCalendarDay.TYPE_WEEKEND : SysCalendarDay.TYPE_WORKDAY);
        return day;
    }

    private void updateDayType(String region, LocalDate date, int dayType, Long holidayId) {
        SysCalendarDay day = calendarDayMapper.selectOne(new LambdaQueryWrapper<SysCalendarDay>()
                .eq(SysCalendarDay::getRegion, normalizeRegion(region))
                .eq(SysCalendarDay::getCalendarDate, date));
        if (day == null) {
            SysCalendarDay created = basicDay(region, date);
            created.setDayType(dayType);
            created.setHolidayId(holidayId);
            calendarDayMapper.insert(created);
        } else {
            day.setDayType(dayType);
            day.setHolidayId(holidayId);
            calendarDayMapper.updateById(day);
        }
    }

    /**
     * 移除某定义对日期的标注：重置为基础类型，或交还给仍覆盖该日期的其他定义。
     * <p>
     * 关键语义：多个定义允许区间重叠（如元旦与公司周年庆同日）。移除其中一个时，
     * 若仍有其他定义覆盖该日期，必须按那个定义的类型重标（ holiday_id 归还），
     * 而不是盲目置基础类型——否则另一个定义会被"连带失效"。
     * excludeHolidayId 为被移除/被更新的定义 id，自身不参与回退查找。
     */
    private void resetToBasicType(String region, LocalDate date, Long excludeHolidayId) {
        SysCalendarDay day = calendarDayMapper.selectOne(new LambdaQueryWrapper<SysCalendarDay>()
                .eq(SysCalendarDay::getRegion, normalizeRegion(region))
                .eq(SysCalendarDay::getCalendarDate, date));
        if (day == null) {
            return;
        }
        LambdaQueryWrapper<SysHoliday> overlap = new LambdaQueryWrapper<SysHoliday>()
                .eq(SysHoliday::getRegion, normalizeRegion(region))
                .le(SysHoliday::getStartDate, date)
                .ge(SysHoliday::getEndDate, date)
                .orderByDesc(SysHoliday::getId)
                .last("LIMIT 1");
        if (excludeHolidayId != null) {
            overlap.ne(SysHoliday::getId, excludeHolidayId);
        }
        SysHoliday other = holidayMapper.selectOne(overlap);
        if (other != null) {
            // 交还给仍覆盖该日期的其他定义（后写入者优先）
            day.setDayType(other.getHolidayType() == SysHoliday.TYPE_HOLIDAY
                    ? SysCalendarDay.TYPE_HOLIDAY : SysCalendarDay.TYPE_ADJUSTED_WORKDAY);
            day.setHolidayId(other.getId());
        } else {
            SysCalendarDay basic = basicDay(region, date);
            day.setDayType(basic.getDayType());
            day.setHolidayId(null);
        }
        calendarDayMapper.updateById(day);
    }
}
