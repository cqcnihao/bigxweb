package com.cqcnihao.bigx.common.datascope;

import cn.dev33.satoken.stp.StpUtil;
import com.cqcnihao.bigx.common.annotation.DataScope;
import com.cqcnihao.bigx.common.annotation.DataScopeType;
import net.sf.jsqlparser.JSQLParserException;
import net.sf.jsqlparser.expression.Expression;
import net.sf.jsqlparser.expression.Parenthesis;
import net.sf.jsqlparser.expression.StringValue;
import net.sf.jsqlparser.expression.operators.conditional.AndExpression;
import net.sf.jsqlparser.expression.operators.relational.EqualsTo;
import net.sf.jsqlparser.expression.operators.relational.ExpressionList;
import net.sf.jsqlparser.expression.operators.relational.InExpression;
import net.sf.jsqlparser.parser.CCJSqlParserUtil;
import net.sf.jsqlparser.schema.Column;
import net.sf.jsqlparser.schema.Table;
import net.sf.jsqlparser.statement.select.PlainSelect;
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

@Intercepts({
        @Signature(type = StatementHandler.class, method = "query", args = {Statement.class, ResultHandler.class}),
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
            if (!(parsed instanceof PlainSelect ps)) {
                log.info("[DataScope] sql is not PlainSelect, skip: {}", originalSql.substring(0, Math.min(120, originalSql.length())));
                return null;
            }
            String column = DEPT_COLUMN;
            if (scopeType == DataScopeType.USER_ID) {
                column = USER_COLUMN;
            }
            DataScope ann = DataScopeHelper.findDataScopeAnnotation(ms);
            if (ann != null && ann.column() != null && !ann.column().isBlank()) {
                column = ann.column();
            }
            String tableAlias = resolveTargetAlias(ps);
            if (tableAlias == null) {
                log.info("[DataScope] cannot resolve table alias, skip");
                return null;
            }
            log.info("[DataScope] target alias={}, column={}, originalWhere={}", tableAlias, column, ps.getWhere());
            Expression scopeCondition = buildScopeExpression(tableAlias, column);
            if (scopeCondition == null) {
                log.info("[DataScope] scopeCondition is null (admin or no-login), skip");
                return null;
            }
            Expression originalWhere = ps.getWhere();
            if (originalWhere == null) {
                ps.setWhere(scopeCondition);
            } else {
                Parenthesis left = new Parenthesis();
                left.setExpression(originalWhere);
                Parenthesis right = new Parenthesis();
                right.setExpression(scopeCondition);
                AndExpression merged = new AndExpression();
                merged.setLeftExpression(left);
                merged.setRightExpression(right);
                ps.setWhere(merged);
            }
            return ps.toString();
        } catch (JSQLParserException e) {
            log.warn("[DataScope] JSQLParser failed for sql: {}", originalSql, e);
            return null;
        }
    }

    private String resolveTargetAlias(PlainSelect ps) {
        if (ps.getFromItem() instanceof Table t) {
            if (t.getAlias() != null && !t.getAlias().getName().isBlank()) {
                return t.getAlias().getName();
            }
            return t.getName();
        }
        return null;
    }

    private Expression buildScopeExpression(String alias, String column) {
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
            return null;
        }
        Long deptId = UserScopeHelper.resolveDeptId(userId);
        log.info("[DataScope] userId={} deptId={}", userId, deptId);
        if (SCOPE_SELF == minScope) {
            EqualsTo eq = new EqualsTo();
            eq.setLeftExpression(new Column(alias + "." + USER_COLUMN));
            eq.setRightExpression(new StringValue(String.valueOf(userId)));
            log.info("[DataScope] SELF scope -> {} = {}", alias + "." + USER_COLUMN, userId);
            return eq;
        }
        if (deptId == null) {
            log.info("[DataScope] deptId is null, fallback to SELF scope for userId={}", userId);
            EqualsTo eq = new EqualsTo();
            eq.setLeftExpression(new Column(alias + "." + USER_COLUMN));
            eq.setRightExpression(new StringValue(String.valueOf(userId)));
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
            ExpressionList<StringValue> list = new ExpressionList<>();
            Set<String> unique = new LinkedHashSet<>(deptIds);
            for (String id : unique) {
                list.addExpressions(new StringValue(id));
            }
            inExpr.setRightExpression(list);
            log.info("[DataScope] DEPT_AND_CHILDREN -> {} IN ({})", alias + "." + DEPT_COLUMN, String.join(", ", unique));
            return inExpr;
        }
        EqualsTo deptEq = new EqualsTo();
        deptEq.setLeftExpression(new Column(alias + "." + DEPT_COLUMN));
        deptEq.setRightExpression(new StringValue(String.valueOf(deptId)));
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
        private static Object sysUserMapperBean = null;
        private static Method selectByIdMethod = null;
        private static Method selectMinDataScopeMethod = null;
        private static Method selectDeptDataScopeMethod = null;

        public static Long resolveDeptId(Long userId) {
            if (userId == null) return null;
            try {
                ensureInit();
                if (sysUserMapperBean == null || selectByIdMethod == null) return null;
                Object user = selectByIdMethod.invoke(sysUserMapperBean, userId);
                if (user == null) return null;
                Method getter = user.getClass().getMethod("getDeptId");
                return (Long) getter.invoke(user);
            } catch (Exception e) {
                return null;
            }
        }

        public static Integer resolveMinDataScope(Long userId) {
            if (userId == null) return SCOPE_SELF;
            try {
                ensureInit();
                if (sysUserMapperBean == null || selectMinDataScopeMethod == null) return SCOPE_SELF;
                Object roleResult = selectMinDataScopeMethod.invoke(sysUserMapperBean, userId);
                int roleScope = roleResult != null ? (Integer) roleResult : SCOPE_SELF;
                // 部门级数据权限(sys_dept.data_scope:1-全部 2-本部门 3-仅本人)
                // 归一化到统一语义(1-ALL 2-部门及以下 3-仅部门 4-仅本人)后与角色范围取最大可见
                if (selectDeptDataScopeMethod != null) {
                    Object deptResult = selectDeptDataScopeMethod.invoke(sysUserMapperBean, userId);
                    Integer deptScope = normalizeDeptScope(deptResult);
                    if (deptScope != null) {
                        roleScope = Math.min(roleScope, deptScope);
                    }
                }
                return roleScope;
            } catch (Exception e) {
                return SCOPE_SELF;
            }
        }

        /** 部门语义(1-全部 2-本部门 3-仅本人) → 统一语义(1-ALL 3-DEPT_ONLY 4-SELF)；非法值返回 null */
        private static Integer normalizeDeptScope(Object raw) {
            if (raw == null) return null;
            switch ((Integer) raw) {
                case 1 -> { return SCOPE_ALL; }
                case 2 -> { return SCOPE_DEPT_ONLY; }
                case 3 -> { return SCOPE_SELF; }
                default -> { return null; }
            }
        }

        private static synchronized void ensureInit() {
            if (initialized) return;
            initialized = true;
            try {
                Class<?> mapperClass = Class.forName("com.cqcnihao.bigx.auth.mapper.SysUserMapper");
                sysUserMapperBean = SpringBeanLookup.getBean(mapperClass);
                if (sysUserMapperBean != null) {
                    selectByIdMethod = mapperClass.getMethod("selectById", Long.class);
                    for (Method m : mapperClass.getMethods()) {
                        if (m.getName().equals("selectMinDataScopeByAllRoles")
                                && m.getParameterCount() == 1
                                && m.getParameterTypes()[0] == Long.class) {
                            selectMinDataScopeMethod = m;
                        }
                        if (m.getName().equals("selectDeptDataScopeByUserId")
                                && m.getParameterCount() == 1
                                && m.getParameterTypes()[0] == Long.class) {
                            selectDeptDataScopeMethod = m;
                        }
                    }
                }
            } catch (ClassNotFoundException e) {
                log.info("SysUserMapper not present, DataScope dept/user lookup disabled");
            } catch (Exception e) {
                log.warn("failed to init UserScopeHelper", e);
            }
        }
    }

    public static class DeptSubDeptHelper {

        private static volatile boolean initialized = false;
        private static java.lang.reflect.Method selectChildrenIdsMethod = null;
        private static Object sysDeptMapperBean = null;

        public static Set<String> getSubDeptIds(Long parentDeptId) {
            if (parentDeptId == null) return Collections.emptySet();
            try {
                ensureInit();
                if (sysDeptMapperBean == null || selectChildrenIdsMethod == null) return Collections.emptySet();
                @SuppressWarnings("unchecked")
                List<Long> result = (List<Long>) selectChildrenIdsMethod.invoke(sysDeptMapperBean, parentDeptId);
                if (result == null || result.isEmpty()) return Collections.emptySet();
                Set<String> set = new LinkedHashSet<>();
                for (Long id : result) {
                    if (id != null) set.add(String.valueOf(id));
                }
                return set;
            } catch (Exception e) {
                return Collections.emptySet();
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
                }
            } catch (ClassNotFoundException e) {
                log.info("SysDeptMapper not on classpath, sub-dept filtering disabled");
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