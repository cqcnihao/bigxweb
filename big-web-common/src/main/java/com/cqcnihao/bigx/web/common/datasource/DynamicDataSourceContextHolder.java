package com.cqcnihao.bigx.web.common.datasource;

import org.springframework.core.NamedInheritableThreadLocal;

public final class DynamicDataSourceContextHolder {

    private static final ThreadLocal<String> CONTEXT_HOLDER = new NamedInheritableThreadLocal<>("dynamic-datasource");

    private DynamicDataSourceContextHolder() {
    }

    public static void setDataSource(String key) {
        CONTEXT_HOLDER.set(key);
    }

    public static String getDataSource() {
        return CONTEXT_HOLDER.get();
    }

    public static void clearDataSource() {
        CONTEXT_HOLDER.remove();
    }
}