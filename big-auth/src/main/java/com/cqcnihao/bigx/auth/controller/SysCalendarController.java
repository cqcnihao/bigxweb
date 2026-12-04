package com.cqcnihao.bigx.auth.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cqcnihao.bigx.auth.dto.HolidayDTO;
import com.cqcnihao.bigx.auth.entity.SysCalendarDay;
import com.cqcnihao.bigx.auth.entity.SysHoliday;
import com.cqcnihao.bigx.auth.service.CalendarService;
import com.cqcnihao.bigx.common.Result;
import com.cqcnihao.bigx.core.exception.BusinessException;
import com.cqcnihao.bigx.encrypt.annotation.SmEncrypt;
import com.cqcnihao.bigx.web.common.annotation.OperationLog;
import com.cqcnihao.bigx.web.common.controller.BaseController;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * 系统日历与节假日接口。
 * <p>
 * 业务系统（请假扣减、工单 SLA、审批超时等）统一通过 /check 与 /workdays 判定，
 * 节假日定义由管理端维护，日历明细自动物化。
 */
/**
 * 类级 @SmEncrypt：与 auth 其它管理端 Controller 一致——
 * 新增/删除节假日请求体走 SM4 信封解密，响应走国密加密。
 * 漏标时前端加密信封不被解密，@Valid 校验会报字段全空（已踩坑修复）。
 */
@SmEncrypt
@Tag(name = "系统日历", description = "日历视图 / 节假日维护 / 工作日判定")
@RestController
@RequiredArgsConstructor
@RequestMapping("/auth/calendar")
public class SysCalendarController extends BaseController {

    private final CalendarService calendarService;

    @Operation(summary = "月视图", description = "该月逐日类型（未初始化自动生成当年基础日历）；region 为空默认 CN")
    @GetMapping("/month")
    @SaCheckPermission("auth:calendar:list")
    public Result<List<SysCalendarDay>> month(@RequestParam int year, @RequestParam int month,
                                              @RequestParam(required = false) String region) {
        requireYear(year);
        if (month < 1 || month > 12) {
            throw new BusinessException("400", "月份必须为 1-12");
        }
        return Result.success(calendarService.monthView(region, year, month));
    }

    @Operation(summary = "单日判定", description = "1-工作日 2-周末 3-节假日 4-调休上班；region 为空默认 CN")
    @GetMapping("/check")
    @SaCheckPermission("auth:calendar:list")
    public Result<SysCalendarDay> check(@RequestParam String date,
                                        @RequestParam(required = false) String region) {
        return Result.success(calendarService.checkDate(region, parseDate(date)));
    }

    @Operation(summary = "区间工作日统计", description = "工作日 + 调休上班天数，跨年自动初始化；region 为空默认 CN")
    @GetMapping("/workdays")
    @SaCheckPermission("auth:calendar:list")
    public Result<Map<String, Object>> workdays(@RequestParam String start, @RequestParam String end,
                                                @RequestParam(required = false) String region) {
        LocalDate s = parseDate(start);
        LocalDate e = parseDate(end);
        requireYear(s.getYear());
        requireYear(e.getYear());
        return Result.success(Map.of(
                "region", region == null || region.isBlank() ? "CN" : region,
                "start", s,
                "end", e,
                "workdays", calendarService.countWorkdays(region, s, e)));
    }

    @Operation(summary = "节假日定义列表", description = "按地区+年份列出法定放假与调休上班定义（年度生效语义）；region 为空默认 CN")
    @GetMapping("/holiday/list")
    @SaCheckPermission("auth:calendar:list")
    public Result<List<SysHoliday>> holidayList(@RequestParam int year,
                                                @RequestParam(required = false) String region) {
        requireYear(year);
        return Result.success(calendarService.listHolidays(region, year));
    }

    @Operation(summary = "日历一致性巡检", description = "检测悬挂 holiday_id 引用与定义区间内类型不符的物化漂移")
    @GetMapping("/consistency")
    @SaCheckPermission("auth:calendar:list")
    public Result<com.cqcnihao.bigx.auth.dto.CalendarConsistencyVO> consistency() {
        return Result.success(calendarService.consistency());
    }

    @Operation(summary = "新增节假日/调休", description = "保存定义并刷新区间日历；1-法定放假 2-调休上班")
    @PostMapping("/holiday")
    @SaCheckPermission("auth:calendar:manage")
    @OperationLog(module = "系统日历", operationType = "create", description = "新增节假日/调休")
    public Result<SysHoliday> createHoliday(@Valid @RequestBody HolidayDTO dto) {
        return Result.success(calendarService.createHoliday(dto));
    }

    @Operation(summary = "修改节假日/调休", description = "旧区间重置为基础类型，新区间按新定义重新标注")
    @PutMapping("/holiday/{id}")
    @SaCheckPermission("auth:calendar:manage")
    @OperationLog(module = "系统日历", operationType = "update", description = "修改节假日/调休")
    public Result<SysHoliday> updateHoliday(@PathVariable Long id, @Valid @RequestBody HolidayDTO dto) {
        return Result.success(calendarService.updateHoliday(id, dto));
    }

    @Operation(summary = "删除节假日/调休", description = "删除定义并将区间日历重置为按星期的基础类型")
    @DeleteMapping("/holiday/{id}")
    @SaCheckPermission("auth:calendar:manage")
    @OperationLog(module = "系统日历", operationType = "delete", description = "删除节假日/调休")
    public Result<Void> deleteHoliday(@PathVariable Long id) {
        calendarService.deleteHoliday(id);
        return Result.success();
    }

    @Operation(summary = "初始化年度日历", description = "生成某年基础日历（INSERT IGNORE 幂等，不覆盖节假日标注）；region 为空默认 CN")
    @PostMapping("/init/{year}")
    @SaCheckPermission("auth:calendar:manage")
    @OperationLog(module = "系统日历", operationType = "create", description = "初始化年度日历")
    public Result<Void> initYear(@PathVariable int year, @RequestParam(required = false) String region) {
        requireYear(year);
        calendarService.initYear(region, year);
        return Result.success();
    }

    // ------------------------------------------------------------------
    // 参数边界
    // ------------------------------------------------------------------

    /** 支持的年份范围：防误输入 500（LocalDate.of 对 0/负年抛异常），防恶意灌数据（自动初始化按年生成 365 行） */
    private static final int MIN_YEAR = 2000;
    private static final int MAX_YEAR = 2100;

    private void requireYear(int year) {
        if (year < MIN_YEAR || year > MAX_YEAR) {
            throw new BusinessException("400", "年份超出支持范围（" + MIN_YEAR + "-" + MAX_YEAR + "）");
        }
    }

    private LocalDate parseDate(String date) {
        try {
            return LocalDate.parse(date);
        } catch (Exception e) {
            throw new BusinessException("400", "日期格式必须为 yyyy-MM-dd: " + date);
        }
    }
}
