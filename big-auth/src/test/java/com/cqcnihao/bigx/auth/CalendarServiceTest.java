package com.cqcnihao.bigx.auth;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.cqcnihao.bigx.auth.dto.HolidayDTO;
import com.cqcnihao.bigx.auth.entity.SysCalendarDay;
import com.cqcnihao.bigx.auth.entity.SysHoliday;
import com.cqcnihao.bigx.auth.mapper.SysCalendarDayMapper;
import com.cqcnihao.bigx.auth.mapper.SysHolidayMapper;
import com.cqcnihao.bigx.auth.service.impl.CalendarServiceImpl;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.apache.ibatis.datasource.pooled.PooledDataSource;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.session.SqlSession;
import org.apache.ibatis.session.SqlSessionFactory;
import org.apache.ibatis.session.SqlSessionFactoryBuilder;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.config.YamlPropertiesFactoryBean;
import org.springframework.core.io.ClassPathResource;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 系统日历与节假日全链路集成测试（真实 MySQL、真实 MyBatis-Plus mapper、真实 CalendarServiceImpl）。
 * <p>
 * 不启动 Spring/Nacos/Redis：手工构建 MybatisConfiguration 并注册实体 TableInfo，
 * 使 LambdaQueryWrapper 与注解 SQL（INSERT IGNORE 批量）均走真实链路。
 * 使用测试年份 <b>2030</b> 与真实业务数据隔离；每轮先清理再执行，结束自动清理。
 */
@DisplayName("系统日历与节假日全链路（真实库）")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class CalendarServiceTest {

    private static final int YEAR = 2030;
    private static final LocalDate NEW_YEAR = LocalDate.of(YEAR, 1, 1);  // 周二
    private static final LocalDate SATURDAY = LocalDate.of(YEAR, 1, 5);  // 周六

    private static SqlSessionFactory factory;
    private static CalendarServiceImpl service;
    private static String jdbcUrl;
    private static String dbUser;
    private static String dbPassword;

    @BeforeAll
    static void setUp() throws Exception {
        loadDatasource();

        PooledDataSource ds = new PooledDataSource("com.mysql.cj.jdbc.Driver", jdbcUrl, dbUser, dbPassword);
        MybatisConfiguration cfg = new MybatisConfiguration();
        // 一级缓存设为 STATEMENT 级：本测试手工持有单一 SqlSession 且 execSql 走独立 JDBC 连接改库，
        // SESSION 级缓存会让跨连接的改动对后续查询不可见（缓存返回旧值）——与 Spring 每请求新
        // SqlSession 的生产行为不一致。STATEMENT 级每条语句后即清缓存，对齐真实语义。
        cfg.setLocalCacheScope(org.apache.ibatis.session.LocalCacheScope.STATEMENT);
        cfg.setEnvironment(new Environment("calendar-test", new JdbcTransactionFactory(), ds));
        // MyBatis-Plus lambda 缓存必须先初始化实体 TableInfo
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(cfg, "");
        TableInfoHelper.initTableInfo(assistant, SysHoliday.class);
        TableInfoHelper.initTableInfo(assistant, SysCalendarDay.class);
        cfg.addMapper(SysCalendarDayMapper.class);
        cfg.addMapper(SysHolidayMapper.class);
        factory = new SqlSessionFactoryBuilder().build(cfg);
        // MP BaseMapper 的 default 方法（selectOne 等）经 GlobalConfig 取 sqlSessionFactory，必须绑定
        com.baomidou.mybatisplus.core.toolkit.GlobalConfigUtils.getGlobalConfig(cfg).setSqlSessionFactory(factory);

        SqlSession session = factory.openSession(true);
        SysCalendarDayMapper dayMapper = session.getMapper(SysCalendarDayMapper.class);
        SysHolidayMapper holidayMapper = session.getMapper(SysHolidayMapper.class);
        service = new CalendarServiceImpl(holidayMapper, dayMapper);

        cleanup();
    }

    @AfterAll
    static void tearDown() throws Exception {
        cleanup();
    }

    @Test
    @Order(1)
    @DisplayName("initYear 生成全年基础日历")
    void initYearCreates365Days() {
        service.initYear(YEAR);
        assertEquals(31, service.monthView(YEAR, 1).size(), "1 月应有 31 行");
        assertEquals(31, service.monthView(YEAR, 12).size(), "12 月应有 31 行");
        assertEquals(SysCalendarDay.TYPE_WORKDAY, service.checkDate(NEW_YEAR).getDayType(),
                "元旦（周二）基础类型应为工作日");
        assertEquals(SysCalendarDay.TYPE_WEEKEND, service.checkDate(SATURDAY).getDayType(),
                "1 月 5 日（周六）应为周末");
    }

    @Test
    @Order(2)
    @DisplayName("法定放假标注 + 幂等初始化不覆盖 + 工作日扣减")
    void holidayMarkSurvivesReinit() {
        long before = service.countWorkdays(NEW_YEAR, LocalDate.of(YEAR, 1, 31));

        SysHoliday holiday = service.createHoliday(dto("测试元旦", SysHoliday.TYPE_HOLIDAY, NEW_YEAR, NEW_YEAR));
        assertNotNull(holiday.getId(), "定义应生成自增 id");
        assertEquals(SysCalendarDay.TYPE_HOLIDAY, service.checkDate(NEW_YEAR).getDayType(), "放假区间应标注为节假日");

        // 重复初始化不覆盖节假日标注（INSERT IGNORE 幂等）
        service.initYear(YEAR);
        assertEquals(SysCalendarDay.TYPE_HOLIDAY, service.checkDate(NEW_YEAR).getDayType(), "重初始化后仍应为节假日");

        assertEquals(before - 1, service.countWorkdays(NEW_YEAR, LocalDate.of(YEAR, 1, 31)),
                "1 天放假应使工作日数减 1");
    }

    @Test
    @Order(3)
    @DisplayName("调休上班把周末转为工作日")
    void adjustedWorkdayConvertsWeekend() {
        long before = service.countWorkdays(NEW_YEAR, LocalDate.of(YEAR, 1, 31));
        service.createHoliday(dto("测试补班", SysHoliday.TYPE_WORKDAY, SATURDAY, SATURDAY));
        assertEquals(SysCalendarDay.TYPE_ADJUSTED_WORKDAY, service.checkDate(SATURDAY).getDayType(),
                "周六补班应标注为调休上班");
        assertEquals(before + 1, service.countWorkdays(NEW_YEAR, LocalDate.of(YEAR, 1, 31)),
                "周六补班应使工作日数加 1");
    }

    @Test
    @Order(4)
    @DisplayName("删除定义后区间按星期恢复基础类型")
    void deleteResetsToBasicType() {
        List<SysHoliday> defs = service.listHolidays(YEAR);
        assertEquals(2, defs.size(), "应有 2 条测试定义");
        for (SysHoliday def : defs) {
            service.deleteHoliday(def.getId());
        }
        SysCalendarDay first = service.checkDate(NEW_YEAR);
        assertEquals(SysCalendarDay.TYPE_WORKDAY, first.getDayType(), "元旦删除后应恢复为周二工作日");
        assertNotEquals(SysCalendarDay.TYPE_HOLIDAY, first.getDayType());
        assertEquals(SysCalendarDay.TYPE_WEEKEND, service.checkDate(SATURDAY).getDayType(), "周六删除补班后应恢复为周末");
        assertTrue(service.listHolidays(YEAR).isEmpty(), "定义应全部删除");
    }

    @Test
    @Order(5)
    @DisplayName("跨月连续区间标注与恢复")
    void crossMonthRange() {
        LocalDate start = LocalDate.of(YEAR, 1, 31);
        LocalDate end = LocalDate.of(YEAR, 2, 3);
        SysHoliday holiday = service.createHoliday(dto("测试春节", SysHoliday.TYPE_HOLIDAY, start, end));
        for (LocalDate d = start; !d.isAfter(end); d = d.plusDays(1)) {
            assertEquals(SysCalendarDay.TYPE_HOLIDAY, service.checkDate(d).getDayType(), d + " 应为节假日");
        }
        service.deleteHoliday(holiday.getId());
        int expected = (end.getDayOfWeek() == DayOfWeek.SATURDAY || end.getDayOfWeek() == DayOfWeek.SUNDAY)
                ? SysCalendarDay.TYPE_WEEKEND : SysCalendarDay.TYPE_WORKDAY;
        assertEquals(expected, service.checkDate(end).getDayType(), "删除后应恢复基础类型");
    }

    @Test
    @Order(6)
    @DisplayName("参数校验：结束日期早于开始日期拒绝")
    void rejectInvertedRange() {
        try {
            service.createHoliday(dto("倒置区间", SysHoliday.TYPE_HOLIDAY,
                    LocalDate.of(YEAR, 3, 10), LocalDate.of(YEAR, 3, 1)));
            throw new AssertionError("倒置区间应抛出异常");
        } catch (Exception e) {
            assertTrue(e.getMessage() != null && e.getMessage().contains("结束日期"),
                    "应报结束日期相关错误，实际: " + e.getMessage());
        }
    }

    @Test
    @Order(7)
    @DisplayName("重叠区间：删除后定义应交还给仍覆盖的其他定义（回归：连带失效缺陷）")
    void deleteOverlapReturnsToOtherDefinition() {
        LocalDate aStart = LocalDate.of(YEAR, 3, 15);
        LocalDate overlapStart = LocalDate.of(YEAR, 3, 18);
        LocalDate overlapEnd = LocalDate.of(YEAR, 3, 20);
        LocalDate bEnd = LocalDate.of(YEAR, 3, 22);
        SysHoliday a = service.createHoliday(dto("重叠A", SysHoliday.TYPE_HOLIDAY, aStart, overlapEnd));
        SysHoliday b = service.createHoliday(dto("重叠B", SysHoliday.TYPE_HOLIDAY, overlapStart, bEnd));

        // 重叠段被后写入的 B 覆盖
        assertEquals(SysCalendarDay.TYPE_HOLIDAY, service.checkDate(overlapStart).getDayType(),
                "重叠段应保持节假日");

        // 删除 B：重叠段 18~20 必须交还给 A（仍为节假日），仅 21~22 恢复基础类型
        service.deleteHoliday(b.getId());
        assertEquals(SysCalendarDay.TYPE_HOLIDAY, service.checkDate(overlapStart).getDayType(),
                "重叠段删除 B 后应交还给 A，保持节假日（缺陷回归点）");
        assertEquals(SysCalendarDay.TYPE_HOLIDAY, service.checkDate(overlapEnd).getDayType(),
                "重叠段末尾同理");
        int tail21 = service.checkDate(LocalDate.of(YEAR, 3, 21)).getDayType();
        assertTrue(tail21 == SysCalendarDay.TYPE_WORKDAY || tail21 == SysCalendarDay.TYPE_WEEKEND,
                "仅 B 独占段应恢复基础类型");

        // 删除 A：全部恢复基础类型
        service.deleteHoliday(a.getId());
        int basic = service.checkDate(aStart).getDayType();
        assertTrue(basic == SysCalendarDay.TYPE_WORKDAY || basic == SysCalendarDay.TYPE_WEEKEND,
                "A 删除后应恢复基础类型");
    }

    @Test
    @Order(8)
    @DisplayName("region 隔离：自定义地区标注不影响默认 CN 区")
    void regionIsolation() {
        LocalDate d = LocalDate.of(YEAR, 4, 10);
        HolidayDTO regionDto = dto("隔离测试", SysHoliday.TYPE_HOLIDAY, d, d);
        regionDto.setRegion("TEST1");
        regionDto.setHolidayKind(SysHoliday.KIND_PARTIAL);
        SysHoliday h = service.createHoliday(regionDto);

        assertEquals("TEST1", h.getRegion(), "region 应按上送归一保留");
        assertEquals(SysHoliday.KIND_PARTIAL, h.getHolidayKind(), "类别应保留");
        assertEquals(SysCalendarDay.TYPE_HOLIDAY, service.checkDate("TEST1", d).getDayType(),
                "TEST1 区该日应为节假日");
        int cnType = service.checkDate(d).getDayType();
        assertTrue(cnType == SysCalendarDay.TYPE_WORKDAY || cnType == SysCalendarDay.TYPE_WEEKEND,
                "默认 CN 区同日不应受 TEST1 标注影响");

        service.deleteHoliday(h.getId());
        int test1After = service.checkDate("TEST1", d).getDayType();
        assertTrue(test1After == SysCalendarDay.TYPE_WORKDAY || test1After == SysCalendarDay.TYPE_WEEKEND,
                "TEST1 删除后应恢复基础类型");
    }

    @Test
    @Order(9)
    @DisplayName("参数边界：跨度超 400 天拒绝、非法节日类别拒绝、非法地区编码拒绝")
    void rejectBoundaryViolations() {
        // 跨度超限（2030-05-01 起 402 天，跨入 2031 年）
        try {
            service.createHoliday(dto("超长区间", SysHoliday.TYPE_HOLIDAY,
                    LocalDate.of(YEAR, 5, 1), LocalDate.of(YEAR, 5, 1).plusDays(401)));
            throw new AssertionError("跨度超 400 天应拒绝");
        } catch (Exception e) {
            assertTrue(e.getMessage().contains("400"), "应报跨度上限错误，实际: " + e.getMessage());
        }
        // 非法节日类别
        try {
            HolidayDTO badKind = dto("非法类别", SysHoliday.TYPE_HOLIDAY,
                    LocalDate.of(YEAR, 5, 10), LocalDate.of(YEAR, 5, 10));
            badKind.setHolidayKind(9);
            service.createHoliday(badKind);
            throw new AssertionError("非法节日类别应拒绝");
        } catch (Exception e) {
            assertTrue(e.getMessage().contains("节日类别"), "应报类别错误，实际: " + e.getMessage());
        }
        // 非法地区编码
        try {
            HolidayDTO badRegion = dto("非法地区", SysHoliday.TYPE_HOLIDAY,
                    LocalDate.of(YEAR, 5, 10), LocalDate.of(YEAR, 5, 10));
            badRegion.setRegion("CN SC!!");
            service.createHoliday(badRegion);
            throw new AssertionError("非法地区编码应拒绝");
        } catch (Exception e) {
            assertTrue(e.getMessage().contains("地区编码"), "应报地区编码错误，实际: " + e.getMessage());
        }
        // 非法 IANA 时区
        try {
            HolidayDTO badTz = dto("非法时区", SysHoliday.TYPE_HOLIDAY,
                    LocalDate.of(YEAR, 5, 10), LocalDate.of(YEAR, 5, 10));
            badTz.setTimezone("Foo/Bar");
            service.createHoliday(badTz);
            throw new AssertionError("非法时区应拒绝");
        } catch (Exception e) {
            assertTrue(e.getMessage().contains("时区"), "应报时区错误，实际: " + e.getMessage());
        }
        assertTrue(service.listHolidays(YEAR).stream()
                        .filter(h -> h.getHolidayName().startsWith("超长") || h.getHolidayName().startsWith("非法"))
                        .findAny().isEmpty(),
                "全部拒绝路径不应落库");
    }

    @Test
    @Order(10)
    @DisplayName("防重复提交：同地区+名称+区间重复创建拒绝，update 改名可保留自身")
    void rejectDuplicateDefinition() {
        LocalDate d = LocalDate.of(YEAR, 6, 15);
        service.createHoliday(dto("防重A", SysHoliday.TYPE_HOLIDAY, d, d));
        try {
            service.createHoliday(dto("防重A", SysHoliday.TYPE_HOLIDAY, d, d));
            throw new AssertionError("完全相同定义应拒绝");
        } catch (Exception e) {
            assertTrue(e.getMessage().contains("已存在"), "应报已存在错误，实际: " + e.getMessage());
        }
        // 同名不同区间不拦（允许同名分段定义）
        SysHoliday second = service.createHoliday(dto("防重A", SysHoliday.TYPE_HOLIDAY,
                LocalDate.of(YEAR, 6, 20), LocalDate.of(YEAR, 6, 20)));
        // update 把自身改成另一份已有定义的区间应拒绝
        try {
            service.updateHoliday(second.getId(), dto("防重A", SysHoliday.TYPE_HOLIDAY, d, d));
            throw new AssertionError("update 撞已有定义应拒绝");
        } catch (Exception e) {
            assertTrue(e.getMessage().contains("已存在"), "update 应报已存在错误，实际: " + e.getMessage());
        }
        service.deleteHoliday(second.getId());
        // 清理首条定义，避免残留
        service.listHolidays(YEAR).stream()
                .filter(h -> "防重A".equals(h.getHolidayName()))
                .forEach(h -> service.deleteHoliday(h.getId()));
    }

    @Test
    @Order(11)
    @DisplayName("一致性巡检：外部改库漂移被检出（类型不符 + 悬挂引用），按相对基线断言")
    void consistencyDetectsManualDrift() throws Exception {
        LocalDate d = LocalDate.of(YEAR, 7, 10);
        SysHoliday h = service.createHoliday(dto("巡检漂移", SysHoliday.TYPE_HOLIDAY, d, d));

        // 基线：共享开发库可能存在历史漂移，按相对数量断言（本用例只对自建漂移负责）
        int baseDangling = service.consistency().getDanglingRefs().size();

        // 制造类型漂移（模拟外部改库）：节假日行被改成工作日
        execSql("UPDATE sys_calendar_day SET day_type=1 WHERE region='CN' AND calendar_date='" + d + "'");
        var report = service.consistency();
        assertEquals(1, report.getTypeMismatches().size(), "类型漂移应被检出");
        assertEquals(SysCalendarDay.TYPE_HOLIDAY, report.getTypeMismatches().get(0).getExpectedType(),
                "放假定义的期望类型应为 3");
        assertEquals("巡检漂移", report.getTypeMismatches().get(0).getHolidayName(),
                "JOIN 应带出定义名称");

        // 制造悬挂引用（模拟外部删定义不删标注）
        execSql("DELETE FROM sys_holiday WHERE id=" + h.getId());
        report = service.consistency();
        assertEquals(0, report.getTypeMismatches().size(), "定义删除后类型不符应随之消除");
        assertEquals(baseDangling + 1, report.getDanglingRefs().size(), "悬挂引用应在基线上 +1 被检出");
        // 本次自建的悬挂必须被检出（并行存在的其他悬挂条目不影响本断言）
        assertTrue(report.getDanglingRefs().stream().anyMatch(r -> r.getHolidayId().equals(h.getId())),
                "自建悬挂 holiday_id=" + h.getId() + " 应被检出，实际列表: "
                        + report.getDanglingRefs().stream()
                        .map(r -> r.getHolidayId() + "x" + r.getRefCount())
                        .toList());
        assertTrue(report.getDanglingRefs().stream()
                        .filter(r -> r.getHolidayId().equals(h.getId()))
                        .allMatch(r -> r.getRefCount() == 1L),
                "自建悬挂引用行数应为 1");
    }

    @Test
    @Order(12)
    @DisplayName("年份边界下沉：定义端点越界年份拒绝（回归：此前仅查询端点有校验）")
    void rejectOutOfRangeYearsOnDefinitionEndpoints() throws Exception {
        // Service 层直接校验：2999 年定义此前会触发整年自动初始化灌数据
        try {
            service.createHoliday(dto("越界年份", SysHoliday.TYPE_HOLIDAY,
                    LocalDate.of(2999, 1, 1), LocalDate.of(2999, 1, 1)));
            throw new AssertionError("越界年份应拒绝");
        } catch (Exception e) {
            assertTrue(e.getMessage().contains("年份超出支持范围"), "应报年份边界错误，实际: " + e.getMessage());
        }
        // 区间横跨边界（起点合法终点越界）同样拒绝
        try {
            service.createHoliday(dto("跨边界区间", SysHoliday.TYPE_HOLIDAY,
                    LocalDate.of(2100, 12, 30), LocalDate.of(2101, 1, 2)));
            throw new AssertionError("终点越界应拒绝");
        } catch (Exception e) {
            assertTrue(e.getMessage().contains("年份超出支持范围"), "应报年份边界错误，实际: " + e.getMessage());
        }
        // 越界区间不应触发任何年份的自动初始化（2999/2101 无落库残留；
        // 注意不能调 checkDate 验证——它本身会对越界年份触发自动初始化）
        try (Connection conn = DriverManager.getConnection(jdbcUrl, dbUser, dbPassword);
             Statement st = conn.createStatement();
             var rs = st.executeQuery("SELECT COUNT(*) FROM sys_calendar_day WHERE year >= 2101 OR year <= 1999")) {
            rs.next();
            assertEquals(0, rs.getInt(1), "越界年份不应有任何日历行落库");
        }
    }

    /** 巡检漂移注入辅助：独立 JDBC 连接执行单条 SQL（模拟绕过 Service 的外部改库） */
    private static void execSql(String sql) throws Exception {
        try (Connection conn = DriverManager.getConnection(jdbcUrl, dbUser, dbPassword);
             Statement st = conn.createStatement()) {
            st.execute(sql);
        }
    }

    // ------------------------------------------------------------------

    private static HolidayDTO dto(String name, int type, LocalDate start, LocalDate end) {
        HolidayDTO dto = new HolidayDTO();
        dto.setHolidayName(name);
        dto.setHolidayType(type);
        dto.setStartDate(start);
        dto.setEndDate(end);
        dto.setRemark("CalendarServiceTest 自动生成");
        return dto;
    }

    /** 清理测试年份的全部数据（定义 + 日历明细） */
    private static void cleanup() throws Exception {
        try (Connection conn = DriverManager.getConnection(jdbcUrl, dbUser, dbPassword);
             Statement st = conn.createStatement()) {
            st.execute("DELETE FROM sys_holiday WHERE year = " + YEAR);
            st.execute("DELETE FROM sys_calendar_day WHERE year = " + YEAR);
        }
    }

    /** 与 DbSchemaDumpTest 同模式：从 application.yml 解析数据源（环境变量占位符展开） */
    private static void loadDatasource() throws Exception {
        YamlPropertiesFactoryBean ypf = new YamlPropertiesFactoryBean();
        ypf.setResources(new ClassPathResource("application.yml"));
        Properties props = ypf.getObject();
        String urlTpl = props.getProperty("spring.datasource.dynamic.datasource.auth.url");
        dbUser = props.getProperty("spring.datasource.dynamic.datasource.auth.username");
        dbPassword = props.getProperty("spring.datasource.dynamic.datasource.auth.password");
        if (urlTpl == null) {
            urlTpl = props.getProperty("spring.datasource.dynamic.datasource.master.url");
            dbUser = props.getProperty("spring.datasource.dynamic.datasource.master.username");
            dbPassword = props.getProperty("spring.datasource.dynamic.datasource.master.password");
        }
        jdbcUrl = resolve(urlTpl);
        dbUser = resolve(dbUser);
        dbPassword = resolve(dbPassword);
    }

    private static String resolve(String raw) {
        if (raw == null) return "";
        java.util.regex.Pattern p = java.util.regex.Pattern.compile("\\$\\{([A-Za-z0-9_.]+):([^{}]*)\\}");
        String cur = raw.trim();
        // 嵌套占位符（如 ${AUTH_DB_HOST:${DB_HOST:127.0.0.1}}}）需由内向外循环剥层
        for (int i = 0; i < 5 && cur.contains("${"); i++) {
            java.util.regex.Matcher m = p.matcher(cur);
            StringBuffer sb = new StringBuffer();
            while (m.find()) {
                String val = System.getProperty(m.group(1));
                if (val == null || val.isEmpty()) val = System.getenv(m.group(1));
                if (val == null || val.isEmpty()) val = m.group(2);
                m.appendReplacement(sb, java.util.regex.Matcher.quoteReplacement(val));
            }
            m.appendTail(sb);
            cur = sb.toString();
        }
        return cur;
    }
}
