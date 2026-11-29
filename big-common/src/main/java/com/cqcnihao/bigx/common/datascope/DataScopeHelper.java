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

    public static MappedStatement resolveMappedStatement(StatementHandler sh) {
        try {
            Field msField = sh.getClass().getDeclaredField("mappedStatement");
            msField.setAccessible(true);
            return (MappedStatement) msField.get(sh);
        } catch (Exception e) {
            return null;
        }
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
            DataScope classAnn = mapperClass.getAnnotation(DataScope.class);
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

    public static void setSql(BoundSql boundSql, String sql) {
        try {
            Field sqlField = BoundSql.class.getDeclaredField("sql");
            sqlField.setAccessible(true);
            sqlField.set(boundSql, sql);
        } catch (Exception ignored) {
        }
    }
}