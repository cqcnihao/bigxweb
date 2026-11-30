package com.cqcnihao.bigx.common.datascope;

import cn.dev33.satoken.stp.StpUtil;
import com.cqcnihao.bigx.common.annotation.DataScope;
import com.cqcnihao.bigx.common.annotation.DataScopeType;
import net.sf.jsqlparser.JSQLParserException;
import net.sf.jsqlparser.expression.Expression;
import net.sf.jsqlparser.expression.LongValue;
import net.sf.jsqlparser.expression.operators.conditional.AndExpression;
import net.sf.jsqlparser.expression.operators.relational.EqualsTo;
import net.sf.jsqlparser.expression.operators.relational.ExpressionList;
import net.sf.jsqlparser.expression.operators.relational.InExpression;
import net.sf.jsqlparser.expression.operators.relational.ParenthesedExpressionList;
import net.sf.jsqlparser.parser.CCJSqlParserUtil;
import net.sf.jsqlparser.schema.Column;
import net.sf.jsqlparser.schema.Table;
import net.sf.jsqlparser.statement.delete.Delete;
import net.sf.jsqlparser.statement.select.PlainSelect;
import net.sf.jsqlparser.statement.update.Update;
import org.apache.ibatis.executor.statement.StatementHandler;
import org.apache.ibatis.mapping.BoundSql;
import org.apache.ibatis.mapping.MappedStatement;
import org.apache.ibatis.plugin.Interceptor;
import org.apache.ibatis.plugin.Intercepts;
import org.apache.ibatis.plugin.Invocation;
import org.apache.ibatis.plugin.Plugin;
import org.apache.ibatis.plugin.Signature;
import org.apache.ibatis.session.ResultHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.lang.reflect.Method;
import java.sql.Connection;
import java.sql.Statement;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Intercepts({
        @Signature(type = StatementHandler.class, method = "prepare", args = {Connection.class, Integer.class})
})
@Component
public class DataScopeInterceptor implements Interceptor {

    private static final Logger log = LoggerFactory.getLogger(DataScopeInterceptor.class);

    private static final String DEPT_COLUMN = "dept_id";
    private static final String USER_COLUMN = "user_id";

    public static final int SCOPE_ALL = 1;
    public static final int SCOPE_DEPT_AND_CHILDREN = 2;
    public static final int SCOPE_DEPT_ONLY = 3;
    public static final int SCOPE_SELF = 4;

    @Override
    public Object intercept(Invocation invocation) throws Throwable {
        StatementHandler statementHandler = (StatementHandler) invocation.getTarget();
        BoundSql boundSql = statementHandler.getBoundSql();
        if (boundSql == null) {
            return invocation.proceed();
        }
        MappedStatement ms = DataScopeHelper.resolveMappedStatement(statementHandler);
        if (ms == null) {
            return invocation.proceed();
        }
        String msId = ms.getId();
        DataScopeType scopeType = DataScopeHelper.isDataScopeProtected(ms);
        if (scopeType == null) {
            return invocation.proceed();
        }
        String originalSql = boundSql.getSql();
        if (originalSql == null || originalSql.isBlank()) {
            return invocation.proceed();
        }
        Long userId = null;
        try {
            userId = StpUtil.getLoginIdAsLong();
        } catch (Exception ignored) {
        }
        log.info("[DataScope] hit MappedStatement={}, scopeType={}, userId={}", msId, scopeType, userId);
        String rewritten = rewriteSql(originalSql, scopeType, ms);
        if (rewritten == null || rewritten.equals(originalSql)) {
            log.info("[DataScope] skip rewrite, reason={}", rewritten == null ? "parse-failed-or-not-supported" : "no-change-needed");
            return invocation.proceed();
        }
        DataScopeHelper.setSql(boundSql, rewritten);
        log.info("[DataScope] rewrite applied [{}]:\n  BEFORE: {}\n  AFTER : {}", msId, originalSql, rewritten);
        return invocation.proceed();
    }

    @Override
    public Object plugin(Object target) {
        return Plugin.wrap(target, this);
    }

    @Override
    public void setProperties(Properties properties) {
    }

    private String rewriteSql(String originalSql, DataScopeType scopeType, MappedStatement ms) {
        try {
            Object parsed = CCJSqlParserUtil.parse(originalSql);
            // SELECT（含 join）：FROM 主表过滤
            if (parsed instanceof PlainSelect ps) {
                if (!(ps.getFromItem() instanceof Table table)) {
                    log.info("[DataScope] from item is not a simple table, skip: {}",
                            originalSql.substring(0, Math.min(120, originalSql.length())));
                    return null;
                }
                DataScope ann = DataScopeHelper.findDataScopeAnnotation(ms);
                String alias = resolveAlias(table);
                String column = resolveColumn(ann, scopeType);
                log.info("[DataScope] target alias={}, column={}, originalWhere={}", alias, column, ps.getWhere());
                Expression scopeCondition = buildScopeExpression(alias, column, resolveSelfColumn(ann));
                if (scopeCondition == null) {
                    return originalSql; // 正常跳过（admin/ALL/未登录），外层据此归因 no-change-needed
                }
                ps.setWhere(mergeWhere(ps.getWhere(), scopeCondition));
                return ps.toString();
            }
            // UPDATE：数据权限同样约束写操作（水平越权防护）
            if (parsed instanceof Update up) {
                Table table = up.getTable();
                if (table == null) return null;
                DataScope ann = DataScopeHelper.findDataScopeAnnotation(ms);
                String alias = resolveAlias(table);
                Expression scopeCondition = buildScopeExpression(alias, resolveColumn(ann, scopeType), resolveSelfColumn(ann));
                if (scopeCondition == null) {
                    return originalSql;
                }
                log.info("[DataScope] UPDATE scope applied, table={}", alias);
                up.setWhere(mergeWhere(up.getWhere(), scopeCondition));
                return up.toString();
            }
            // DELETE：同上
            if (parsed instanceof Delete del) {
                Table table = del.getTable();
                if (table == null) return null;
                DataScope ann = DataScopeHelper.findDataScopeAnnotation(ms);
                String alias = resolveAlias(table);
                Expression scopeCondition = buildScopeExpression(alias, resolveColumn(ann, scopeType), resolveSelfColumn(ann));
                if (scopeCondition == null) {
                    return originalSql;
                }
                log.info("[DataScope] DELETE scope applied, table={}", alias);
                del.setWhere(mergeWhere(del.getWhere(), scopeCondition));
                return del.toString();
            }
            log.info("[DataScope] sql type not supported for scope rewrite, skip: {}",
                    originalSql.substring(0, Math.min(120, originalSql.length())));
            return null;
        } catch (JSQLParserException e) {
            log.warn("[DataScope] JSQLParser failed for sql: {}", originalSql, e);
            return null;
        } catch (Exception e) {
            log.warn("[DataScope] rewrite failed unexpectedly, skip", e);
            return null;
        }
    }

    private String resolveAlias(Table t) {
        if (t.getAlias() != null && !t.getAlias().getName().isBlank()) {
            return t.getAlias().getName();
        }
        return t.getName();
    }

    private String resolveColumn(DataScope ann, DataScopeType scopeType) {
        String column = scopeType == DataScopeType.USER_ID ? USER_COLUMN : DEPT_COLUMN;
        if (ann != null && ann.column() != null && !ann.column().isBlank()) {
            column = ann.column();
        }
        return column;
    }

    private String resolveSelfColumn(DataScope ann) {
        return ann != null && ann.selfColumn() != null && !ann.selfColumn().isBlank()
                ? ann.selfColumn() : USER_COLUMN;
    }

    /** WHERE 合并：JSqlParser 5.x 用 ParenthesedExpressionList 括号包装（Parenthesis 已废弃且空构造越界） */
    private Expression mergeWhere(Expression existing, Expression scopeCondition) {
        if (existing == null) {
            return scopeCondition;
        }
        ParenthesedExpressionList<Expression> left = new ParenthesedExpressionList<>(existing);
        ParenthesedExpressionList<Expression> right = new ParenthesedExpressionList<>(scopeCondition);
        return new AndExpression(left, right);
    }

    private Expression buildScopeExpression(String alias, String column, String selfColumn) {
        Long userId;
        try {
            userId = StpUtil.getLoginIdAsLong();
        } catch (Exception e) {
            log.info("[DataScope] not logged in, skip scope");
            return null;
        }
        if (userId == null) {
            log.info("[DataScope] userId is null, skip scope");
            return null;
        }
        Integer minScope = UserScopeHelper.resolveMinDataScope(userId);
        if (minScope == null) {
            minScope = SCOPE_SELF;
        }
        log.info("[DataScope] userId={}, resolved minScope={} ({})", userId, minScope, scopeLabel(minScope));
        if (SCOPE_ALL == minScope) {
            log.info("[DataScope] scope=ALL, no condition appended (admin or full-access role)");
            return null; // 交给调用方按 no-change-needed 归因
        }
        Long deptId = UserScopeHelper.resolveDeptId(userId);
        log.info("[DataScope] userId={} deptId={}", userId, deptId);
        if (SCOPE_SELF == minScope) {
            EqualsTo eq = new EqualsTo();
            eq.setLeftExpression(new Column(alias + "." + selfColumn));
            eq.setRightExpression(new LongValue(userId));
            log.info("[DataScope] SELF scope -> {} = {}", alias + "." + selfColumn, userId);
            return eq;
        }
        if (deptId == null) {
            log.info("[DataScope] deptId is null, fallback to SELF scope for userId={}", userId);
            EqualsTo eq = new EqualsTo();
            eq.setLeftExpression(new Column(alias + "." + selfColumn));
            eq.setRightExpression(new LongValue(userId));
            return eq;
        }
        if (SCOPE_DEPT_AND_CHILDREN == minScope) {
            List<String> deptIds = new ArrayList<>();
            deptIds.add(String.valueOf(deptId));
            Set<String> children = DeptSubDeptHelper.getSubDeptIds(deptId);
            if (children != null && !children.isEmpty()) {
                deptIds.addAll(children);
                log.info("[DataScope] DEPT_AND_CHILDREN scope, parentDept={}, children={}", deptId, children);
            } else {
                log.info("[DataScope] DEPT_AND_CHILDREN scope, parentDept={}, no children found", deptId);
            }
            InExpression inExpr = new InExpression();
            inExpr.setLeftExpression(new Column(alias + "." + DEPT_COLUMN));
            // JSqlParser 5.x：右侧必须用 ParenthesedExpressionList 才渲染括号 IN (...)
            ParenthesedExpressionList<LongValue> list = new ParenthesedExpressionList<>();
            Set<String> unique = new LinkedHashSet<>(deptIds);
            for (String id : unique) {
                list.addExpressions(new LongValue(id));
            }
            inExpr.setRightExpression(list);
            log.info("[DataScope] DEPT_AND_CHILDREN -> {} IN ({})", alias + "." + DEPT_COLUMN, String.join(", ", unique));
            return inExpr;
        }
        EqualsTo deptEq = new EqualsTo();
        deptEq.setLeftExpression(new Column(alias + "." + DEPT_COLUMN));
        deptEq.setRightExpression(new LongValue(deptId));
        log.info("[DataScope] DEPT_ONLY scope -> {} = {}", alias + "." + DEPT_COLUMN, deptId);
        return deptEq;
    }

    private static String scopeLabel(int scope) {
        return switch (scope) {
            case SCOPE_ALL -> "ALL";
            case SCOPE_DEPT_AND_CHILDREN -> "DEPT_AND_CHILDREN";
            case SCOPE_DEPT_ONLY -> "DEPT_ONLY";
            case SCOPE_SELF -> "SELF";
            default -> "UNKNOWN(" + scope + ")";
        };
    }

    public static class UserScopeHelper {

        private static volatile boolean initialized = false;
        // 方案A：big-auth 模块的 SysUserMapper（big-auth 进程内，主库即 auth 库）
        private static Object sysUserMapperBean = null;
        private static Method selectByIdMethod = null;
        private static Method selectMinDataScopeMethod = null;
        private static Method selectDeptDataScopeMethod = null;
        // 方案B：反射调用 big-web-common 的 AuthScopeJdbc（JDBC 直连路由数据源，绕开事务连接绑定）。
        // 不能走 AuthMapper/@DS：Spring 事务开启时即绑定 Connection（business 库），
        // 事务内 ThreadLocal 切库无效，会报 Table 'big_business.sys_role' doesn't exist。
        private static final String AUTH_SCOPE_JDBC = "com.cqcnihao.bigx.web.common.datasource.AuthScopeJdbc";
        private static Method jdbcDeptIdMethod = null;
        private static Method jdbcMinScopeMethod = null;
        private static Method jdbcDeptScopeMethod = null;
        private static volatile boolean authDsInitFailed = false;
        // 范围解析短 TTL 缓存：范围数据变更频率极低（调整角色/部门才变），
        // 高频场景下每条业务 SQL 解析 2~3 次跨库查询是纯重复负载。null 也缓存以防穿透。
        private static final long CACHE_TTL_MS = 60_000L;
        private static final int CACHE_MAX_ENTRIES = 10_000;
        private static final Map<Long, CacheEntry> DEPT_ID_CACHE = new ConcurrentHashMap<>();
        private static final Map<Long, CacheEntry> MIN_SCOPE_CACHE = new ConcurrentHashMap<>();

        /** 缓存条目：value 可为 null（无部门/无角色用户，缓存空值防穿透） */
        private record CacheEntry(Object value, long cachedAt) {
        }

        @SuppressWarnings("unchecked")
        private static <T> T cached(Map<Long, CacheEntry> cache, Long userId, java.util.function.Supplier<T> loader) {
            CacheEntry e = cache.get(userId);
            if (e != null && System.currentTimeMillis() - e.cachedAt() < CACHE_TTL_MS) {
                return (T) e.value();
            }
            T v = loader.get();
            if (cache.size() >= CACHE_MAX_ENTRIES) {
                cache.clear(); // 简单保护：超限整体清空重新惰性加载
            }
            cache.put(userId, new CacheEntry(v, System.currentTimeMillis()));
            return v;
        }

        public static Long resolveDeptId(Long userId) {
            if (userId == null) return null;
            try {
                ensureInit();
                if (sysUserMapperBean != null && selectByIdMethod != null) {
                    Object user = selectByIdMethod.invoke(sysUserMapperBean, userId);
                    if (user == null) return null;
                    Method getter = user.getClass().getMethod("getDeptId");
                    return (Long) getter.invoke(user);
                }
                Object r = cached(DEPT_ID_CACHE, userId, () -> {
                    try {
                        initScopeJdbc();
                        return jdbcDeptIdMethod != null ? jdbcDeptIdMethod.invoke(null, userId) : null;
                    } catch (RuntimeException re) {
                        throw re;
                    } catch (Exception inner) {
                        throw new IllegalStateException(inner);
                    }
                });
                return r == null ? null : ((Number) r).longValue();
            } catch (Exception e) {
                log.warn("[DataScope] resolveDeptId failed, fallback null, userId={}", userId, e);
                return null;
            }
        }

        public static Integer resolveMinDataScope(Long userId) {
            if (userId == null) return SCOPE_SELF;
            try {
                return cached(MIN_SCOPE_CACHE, userId, () -> {
                    try {
                        ensureInit();
                        Integer roleScope;
                        Integer deptScopeRaw;
                        if (sysUserMapperBean != null && selectMinDataScopeMethod != null) {
                            roleScope = (Integer) selectMinDataScopeMethod.invoke(sysUserMapperBean, userId);
                            deptScopeRaw = selectDeptDataScopeMethod != null
                                    ? (Integer) selectDeptDataScopeMethod.invoke(sysUserMapperBean, userId) : null;
                        } else {
                            initScopeJdbc();
                            roleScope = jdbcMinScopeMethod != null
                                    ? (Integer) jdbcMinScopeMethod.invoke(null, userId) : null;
                            deptScopeRaw = jdbcDeptScopeMethod != null
                                    ? (Integer) jdbcDeptScopeMethod.invoke(null, userId) : null;
                        }
                        int effective = roleScope != null ? roleScope : SCOPE_SELF;
                        // 部门级数据权限(sys_dept.data_scope:1-全部 2-本部门 3-仅本人)
                        // 1=全部 为默认值不干预（跟随角色范围）；2/3 为组织硬约束，收紧角色范围（数字大=更严格）
                        Integer deptScope = normalizeDeptScope(deptScopeRaw);
                        if (deptScope != null) {
                            effective = Math.max(effective, deptScope);
                        }
                        return effective;
                    } catch (RuntimeException re) {
                        throw re;
                    } catch (Exception inner) {
                        throw new IllegalStateException(inner);
                    }
                });
            } catch (Exception e) {
                log.warn("[DataScope] resolveMinDataScope failed, fallback SELF, userId={}", userId, e);
                return SCOPE_SELF;
            }
        }

        /** 部门语义(1-全部 2-本部门 3-仅本人)：1→null(不干预，跟随角色) 2→DEPT_ONLY 3→SELF；非法值返回 null */
        private static Integer normalizeDeptScope(Object raw) {
            if (raw == null) return null;
            switch ((Integer) raw) {
                case 1 -> { return null; }
                case 2 -> { return SCOPE_DEPT_ONLY; }
                case 3 -> { return SCOPE_SELF; }
                default -> { return null; }
            }
        }

        private static synchronized void ensureInit() {
            if (initialized) return;
            initialized = true;
            // 方案A：big-auth 模块在 classpath（big-auth 进程内）
            try {
                Class<?> mapperClass = Class.forName("com.cqcnihao.bigx.auth.mapper.SysUserMapper");
                sysUserMapperBean = SpringBeanLookup.getBean(mapperClass);
                if (sysUserMapperBean != null) {
                    selectByIdMethod = mapperClass.getMethod("selectById", Long.class);
                    selectMinDataScopeMethod = findMethod(mapperClass, "selectMinDataScopeByAllRoles");
                    selectDeptDataScopeMethod = findMethod(mapperClass, "selectDeptDataScopeByUserId");
                    log.info("UserScopeHelper: SysUserMapper resolved (in-process auth)");
                }
            } catch (ClassNotFoundException e) {
                log.info("SysUserMapper not present, scope lookup via direct JDBC on routing datasource");
            } catch (Exception e) {
                log.warn("failed to init UserScopeHelper(SysUserMapper)", e);
            }
        }

        private static Method findMethod(Class<?> clazz, String name) {
            for (Method m : clazz.getMethods()) {
                if (m.getName().equals(name)
                        && m.getParameterCount() == 1
                        && m.getParameterTypes()[0] == Long.class) {
                    return m;
                }
            }
            return null;
        }

        private static Integer asInt(Object v) {
            return v == null ? null : ((Number) v).intValue();
        }

        /** 懒初始化 AuthScopeJdbc 反射句柄（big-web-common 在 classpath 时） */
        private static synchronized void initScopeJdbc() {
            if (jdbcDeptIdMethod != null || authDsInitFailed) return;
            try {
                Class<?> jdbc = Class.forName(AUTH_SCOPE_JDBC);
                jdbcDeptIdMethod = jdbc.getMethod("queryUserDeptId", Long.class);
                jdbcMinScopeMethod = jdbc.getMethod("queryMinDataScope", Long.class);
                jdbcDeptScopeMethod = jdbc.getMethod("queryDeptDataScope", Long.class);
                log.info("[DataScope] AuthScopeJdbc resolved (direct JDBC on routing datasource)");
            } catch (ClassNotFoundException e) {
                log.warn("[DataScope] AuthScopeJdbc not on classpath, scope lookup disabled, fallback SELF");
                authDsInitFailed = true;
            } catch (Exception e) {
                log.warn("[DataScope] failed to init AuthScopeJdbc reflection", e);
                authDsInitFailed = true;
            }
        }
    }

    public static class DeptSubDeptHelper {

        private static volatile boolean initialized = false;
        private static java.lang.reflect.Method selectChildrenIdsMethod = null;
        private static Object sysDeptMapperBean = null;
        // 方案B：反射 AuthScopeJdbc.queryChildDeptIds（JDBC 直连，事务安全）
        private static volatile boolean jdbcChildrenInitFailed = false;
        private static volatile java.lang.reflect.Method jdbcChildrenMethod = null;

        public static Set<String> getSubDeptIds(Long parentDeptId) {
            if (parentDeptId == null) return Collections.emptySet();
            try {
                ensureInit();
                // 方案A：big-auth 进程内 SysDeptMapper
                if (sysDeptMapperBean != null && selectChildrenIdsMethod != null) {
                    @SuppressWarnings("unchecked")
                    List<Long> result = (List<Long>) selectChildrenIdsMethod.invoke(sysDeptMapperBean, parentDeptId);
                    return toIdSet(result);
                }
                // 方案B：AuthScopeJdbc 递归 CTE 直连（big-business 等下游进程）
                initJdbcChildren();
                if (jdbcChildrenMethod != null) {
                    @SuppressWarnings("unchecked")
                    List<Long> result = (List<Long>) jdbcChildrenMethod.invoke(null, parentDeptId);
                    return toIdSet(result);
                }
                return Collections.emptySet();
            } catch (Exception e) {
                log.warn("[DataScope] getSubDeptIds failed, parentDeptId={}", parentDeptId, e);
                return Collections.emptySet();
            }
        }

        private static Set<String> toIdSet(List<Long> list) {
            if (list == null || list.isEmpty()) return Collections.emptySet();
            Set<String> set = new LinkedHashSet<>();
            for (Long id : list) {
                if (id != null) set.add(String.valueOf(id));
            }
            return set;
        }

        private static void initJdbcChildren() {
            if (jdbcChildrenMethod != null || jdbcChildrenInitFailed) return;
            synchronized (DeptSubDeptHelper.class) {
                if (jdbcChildrenMethod == null && !jdbcChildrenInitFailed) {
                    try {
                        Class<?> jdbc = Class.forName(
                                "com.cqcnihao.bigx.web.common.datasource.AuthScopeJdbc");
                        jdbcChildrenMethod = jdbc.getMethod("queryChildDeptIds", Long.class);
                        log.info("[DataScope] DeptSubDeptHelper: AuthScopeJdbc.queryChildDeptIds resolved");
                    } catch (ClassNotFoundException e) {
                        log.warn("[DataScope] AuthScopeJdbc not on classpath, DEPT_AND_CHILDREN degrades to DEPT_ONLY");
                        jdbcChildrenInitFailed = true;
                    } catch (Exception e) {
                        log.warn("[DataScope] failed to init AuthScopeJdbc children reflection", e);
                        jdbcChildrenInitFailed = true;
                    }
                }
            }
        }

        private static synchronized void ensureInit() {
            if (initialized) return;
            initialized = true;
            try {
                Class<?> mapperClass = Class.forName("com.cqcnihao.bigx.auth.mapper.SysDeptMapper");
                sysDeptMapperBean = SpringBeanLookup.getBean(mapperClass);
                if (sysDeptMapperBean != null) {
                    selectChildrenIdsMethod = mapperClass.getMethod("selectAllChildrenIds", Long.class);
                    log.info("[DataScope] DeptSubDeptHelper: SysDeptMapper resolved (in-process auth)");
                }
            } catch (ClassNotFoundException e) {
                log.info("[DataScope] SysDeptMapper not on classpath, sub-dept lookup via AuthScopeJdbc");
            } catch (Exception e) {
                log.warn("failed to init DeptSubDeptHelper", e);
            }
        }
    }

    public static class SpringBeanLookup {

        public static Object getBean(Class<?> clazz) {
            try {
                Class<?> utilClass = Class.forName("cn.hutool.extra.spring.SpringUtil");
                Method getBean = utilClass.getMethod("getBean", Class.class);
                return getBean.invoke(null, clazz);
            } catch (Exception e) {
                try {
                    Class<?> ctxClass = Class.forName("org.springframework.web.context.request.RequestContextHolder");
                    Object rc = ctxClass.getMethod("getRequestAttributes").invoke(null);
                    if (rc != null) {
                        Object servletCtx = rc.getClass().getMethod("getApplicationScope").invoke(rc);
                        Object webAppCtx = servletCtx.getClass().getMethod("getApplicationContext").invoke(servletCtx);
                        return webAppCtx.getClass().getMethod("getBean", Class.class).invoke(webAppCtx, clazz);
                    }
                } catch (Exception ignored) {
                }
                return null;
            }
        }
    }
}