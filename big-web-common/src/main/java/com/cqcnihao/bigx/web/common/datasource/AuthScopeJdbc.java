package com.cqcnihao.bigx.web.common.datasource;

import com.cqcnihao.bigx.common.datascope.DataScopeInterceptor.SpringBeanLookup;
import lombok.extern.slf4j.Slf4j;

import javax.sql.DataSource;
import java.lang.reflect.Field;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * auth 库(cqc_db)统一 JDBC 直连查询工具。
 * <p>
 * 为什么不走 AuthMapper/@DS：Spring 事务开启时即通过 DataSourceUtils 绑定 Connection（business 库），
 * 事务内所有 SQL 复用该连接，@DS 的 ThreadLocal 切库失效，会报
 * Table 'big_business.sys_role' doesn't exist。本工具直接向路由数据源要独立连接
 * （仍走 Druid 连接池借出/归还，只是不经过 SqlSessionTemplate），事务内外行为一致。
 */
@Slf4j
public final class AuthScopeJdbc {

    private static final String AUTH_DS_KEY = "auth";

    private static volatile DataSource routingDs = null;
    private static volatile boolean initFailed = false;
    private static volatile boolean poolInfoLogged = false;

    private AuthScopeJdbc() {
    }

    /** 用户所属部门 id（未归属部门返回 null） */
    public static Long queryUserDeptId(Long userId) {
        Object r = queryScalar("SELECT u.dept_id FROM sys_user u WHERE u.id = ?", userId, 1);
        return r == null ? null : ((Number) r).longValue();
    }

    /** 用户数据权限（角色维度，含部门绑定角色）：MIN(sys_role.data_scope) */
    public static Integer queryMinDataScope(Long userId) {
        Object r = queryScalar("SELECT MIN(r.data_scope) FROM sys_role r WHERE r.status = 1 AND r.role_code IN (" +
                "SELECT ur.role_code FROM sys_user_role ur WHERE ur.user_id = ? UNION " +
                "SELECT dr.role_code FROM sys_dept_role dr INNER JOIN sys_user u ON dr.dept_id = u.dept_id WHERE u.id = ?)",
                userId, 2);
        return r == null ? null : ((Number) r).intValue();
    }

    /** 用户所属部门的数据权限(sys_dept.data_scope)：1-全部 2-本部门 3-仅本人 */
    public static Integer queryDeptDataScope(Long userId) {
        Object r = queryScalar("SELECT d.data_scope FROM sys_dept d " +
                "INNER JOIN sys_user u ON u.dept_id = d.id WHERE u.id = ? AND d.status = 1", userId, 1);
        return r == null ? null : ((Number) r).intValue();
    }

    /** 用户角色码 = 直绑角色 + 部门绑定角色（继承） */
    public static List<String> queryRoleCodes(Long userId) {
        return queryColumn("SELECT DISTINCT r.role_code FROM sys_role r " +
                "INNER JOIN sys_user_role ur ON r.role_code = ur.role_code " +
                "WHERE ur.user_id = ? AND r.status = 1 " +
                "UNION " +
                "SELECT DISTINCT r.role_code FROM sys_role r " +
                "INNER JOIN sys_dept_role dr ON r.role_code = dr.role_code " +
                "INNER JOIN sys_user u ON dr.dept_id = u.dept_id " +
                "WHERE u.id = ? AND r.status = 1", userId, 2);
    }

    /** 用户权限码 = 直绑角色 + 部门绑定角色 所挂权限码并集 */
    public static List<String> queryPermissionCodes(Long userId) {
        return queryColumn("SELECT DISTINCT p.perm_code FROM sys_permission p " +
                "INNER JOIN sys_role_permission rp ON p.perm_code = rp.perm_code " +
                "WHERE p.status = 1 AND rp.role_code IN (" +
                "SELECT ur.role_code FROM sys_user_role ur WHERE ur.user_id = ? " +
                "UNION " +
                "SELECT dr.role_code FROM sys_dept_role dr INNER JOIN sys_user u ON dr.dept_id = u.dept_id WHERE u.id = ?)",
                userId, 2);
    }

    /** 指定部门的全部子部门 id（含自身外的后代，MySQL 8 递归 CTE） */
    public static List<Long> queryChildDeptIds(Long deptId) {
        List<String> rows = queryColumn("WITH RECURSIVE dept_tree AS (" +
                "SELECT id FROM sys_dept WHERE id = ? AND status = 1 " +
                "UNION ALL " +
                "SELECT d.id FROM sys_dept d INNER JOIN dept_tree t ON d.parent_id = t.id WHERE d.status = 1" +
                ") SELECT id FROM dept_tree WHERE id <> ?", deptId, 2);
        List<Long> ids = new ArrayList<>();
        for (String r : rows) {
            try {
                ids.add(Long.parseLong(r));
            } catch (NumberFormatException ignored) {
            }
        }
        return ids;
    }

    private static Object queryScalar(String sql, Long userId, int paramCount) {
        try (Connection conn = borrowAuthConnection()) {
            if (conn == null) return null;
            logConnection(conn, sql);
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                for (int i = 1; i <= paramCount; i++) {
                    ps.setLong(i, userId);
                }
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? rs.getObject(1) : null;
                }
            }
        } catch (Exception e) {
            log.warn("[AuthScopeJdbc] query failed, sql={}", sql, e);
            return null;
        }
    }

    private static List<String> queryColumn(String sql, Long userId, int paramCount) {
        List<String> list = new ArrayList<>();
        try (Connection conn = borrowAuthConnection()) {
            if (conn == null) return list;
            logConnection(conn, sql);
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                for (int i = 1; i <= paramCount; i++) {
                    ps.setLong(i, userId);
                }
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        String v = rs.getString(1);
                        if (v != null) {
                            list.add(v);
                        }
                    }
                }
            }
        } catch (Exception e) {
            log.warn("[AuthScopeJdbc] query failed, sql={}", sql, e);
        }
        return list;
    }

    /**
     * 从路由数据源借出 auth 库的独立连接（池借出，用完归还）。
     * ThreadLocal 设 key 后 getConnection() 按 key 路由；拿独立连接绕开事务连接绑定。
     */
    private static Connection borrowAuthConnection() throws Exception {
        DataSource ds = routing();
        if (ds == null) return null;
        DynamicDataSourceContextHolder.setDataSource(AUTH_DS_KEY);
        try {
            return ds.getConnection();
        } finally {
            DynamicDataSourceContextHolder.clearDataSource();
        }
    }

    private static DataSource routing() {
        if (routingDs != null || initFailed) {
            return routingDs;
        }
        synchronized (AuthScopeJdbc.class) {
            if (routingDs == null && !initFailed) {
                try {
                    Object bean = SpringBeanLookup.getBean(DataSource.class);
                    routingDs = (DataSource) bean;
                    logPoolInfo(routingDs);
                } catch (Exception e) {
                    log.warn("[AuthScopeJdbc] routing datasource not available", e);
                    initFailed = true;
                }
            }
        }
        return routingDs;
    }

    private static void logConnection(Connection conn, String sql) {
        String catalog;
        try {
            catalog = conn.getCatalog();
        } catch (Exception e) {
            catalog = "unknown";
        }
        log.info("[AuthScopeJdbc] query on db=[{}], sql={}", catalog, sql);
        if (!poolInfoLogged) {
            poolInfoLogged = true;
            logPoolInfo(routingDs);
        }
    }

    /** 打印路由数据源内部各 key 的连接池信息（证明走的是 Druid 池借还） */
    private static void logPoolInfo(DataSource routing) {
        try {
            Class<?> c = routing.getClass();
            while (c != null) {
                try {
                    Field f = c.getDeclaredField("targetDataSources");
                    f.setAccessible(true);
                    Object targets = f.get(routing);
                    if (targets instanceof Map<?, ?> map) {
                        for (Map.Entry<?, ?> entry : map.entrySet()) {
                            Object pool = entry.getValue();
                            log.info("[AuthScopeJdbc] ds pool: key=[{}], pool={}, url={}, initialSize={}, maxActive={}",
                                    entry.getKey(), pool.getClass().getSimpleName(),
                                    invokeGetter(pool, "getUrl"),
                                    invokeGetter(pool, "getInitialSize"), invokeGetter(pool, "getMaxActive"));
                        }
                    }
                    return;
                } catch (NoSuchFieldException e) {
                    c = c.getSuperclass();
                }
            }
        } catch (Exception e) {
            log.debug("[AuthScopeJdbc] pool info not available: {}", e.getMessage());
        }
    }

    private static String invokeGetter(Object target, String method) {
        try {
            Object v = target.getClass().getMethod(method).invoke(target);
            return v == null ? "n/a" : String.valueOf(v);
        } catch (Exception e) {
            return "n/a";
        }
    }
}
