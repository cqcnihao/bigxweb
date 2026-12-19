package com.cqcnihao.bigx.flowjet.common.helper;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 动态 UPDATE / WHERE 拼装，值全部走占位符。 */
public final class ParamHelper {

    private final Map<String, Object> values = new LinkedHashMap<>();

    private ParamHelper() {}

    public static ParamHelper create() { return new ParamHelper(); }

    public ParamHelper add(String column, Object value) {
        if (value != null) {
            values.put(column, value);
        }
        return this;
    }

    public String setClause() {
        List<String> parts = new ArrayList<>();
        values.keySet().forEach(k -> parts.add(k + "=?"));
        return String.join(",", parts);
    }

    public String whereClause() {
        List<String> parts = new ArrayList<>();
        values.keySet().forEach(k -> parts.add(k + "=?"));
        return String.join(" AND ", parts);
    }

    public Object[] args() {
        return values.values().toArray();
    }

    public boolean isEmpty() {
        return values.isEmpty();
    }
}
