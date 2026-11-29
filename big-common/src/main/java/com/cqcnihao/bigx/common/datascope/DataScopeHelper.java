package com.cqcnihao.bigx.common.datascope;

import com.cqcnihao.bigx.common.annotation.DataScope;
import com.cqcnihao.bigx.common.annotation.DataScopeType;
import org.apache.ibatis.builder.StaticSqlSource;
import org.apache.ibatis.executor.statement.StatementHandler;
import org.apache.ibatis.mapping.BoundSql;
import org.apache.ibatis.mapping.MappedStatement;
import org.apache.ibatis.mapping.SqlSource;

import java.lang.reflect.Field;

public final class DataScopeHelper {

    private DataScopeHelper() {
    }

    /**
     * 从 StatementHandler 解析 MappedStatement。
     * 注意：MyBatis 默认 StatementHandler 是 RoutingStatementHandler，mappedStatement 字段
     * 在其 delegate（BaseStatementHandler 层级）上，需先解包再沿类层次向上查找。
     */
    public static MappedStatement resolveMappedStatement(StatementHandler sh) {
        try {
            try {
                Field delegateField = sh.getClass().getDeclaredField("delegate");
                delegateField.setAccessible(true);
                Object delegate = delegateField.get(sh);
                if (delegate instanceof StatementHandler inner) {
                    sh = inner;
                }
            } catch (NoSuchFieldException ignored) {
                // 非 RoutingStatementHandler（如直接为 PreparedStatementHandler），无需解包
            }
            Class<?> c = sh.getClass();
            while (c != null) {
                try {
                    Field msField = c.getDeclaredField("mappedStatement");
                    msField.setAccessible(true);
                    return (MappedStatement) msField.get(sh);
                } catch (NoSuchFieldException e) {
                    c = c.getSuperclass();
                }
            }
        } catch (Exception e) {
            // 反射失败时返回 null，拦截器按未命中处理
        }
        return null;
    }

    public static DataScopeType isDataScopeProtected(MappedStatement ms) {
        DataScope ann = findDataScopeAnnotation(ms);
        if (ann == null) return null;
        return ann.value();
    }

    public static DataScope findDataScopeAnnotation(MappedStatement ms) {
        try {
            String id = ms.getId();
            String className = id.substring(0, id.lastIndexOf('.'));
            String methodName = id.substring(id.lastIndexOf('.') + 1);
            Class<?> mapperClass = Class.forName(className);
            // 类级注解：沿类/接口层级递归查找（支持业务 Mapper 继承 DataScopeMapper 基接口）
            DataScope classAnn = findClassAnnotationRecursive(mapperClass);
            if (classAnn != null) return classAnn;
            for (java.lang.reflect.Method m : mapperClass.getMethods()) {
                if (m.getName().equals(methodName)) {
                    DataScope methodAnn = m.getAnnotation(DataScope.class);
                    if (methodAnn != null) return methodAnn;
                }
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    /** 递归查找类及其所有父接口上的 @DataScope 注解（Java 注解不随接口继承，需手动向上查） */
    private static DataScope findClassAnnotationRecursive(Class<?> cls) {
        DataScope ann = cls.getAnnotation(DataScope.class);
        if (ann != null) return ann;
        for (Class<?> iface : cls.getInterfaces()) {
            ann = findClassAnnotationRecursive(iface);
            if (ann != null) return ann;
        }
        return null;
    }

    public static void setSql(BoundSql boundSql, String sql) {
        try {
            Field sqlField = BoundSql.class.getDeclaredField("sql");
            sqlField.setAccessible(true);
            sqlField.set(boundSql, sql);
        } catch (Exception ignored) {
        }
    }
}