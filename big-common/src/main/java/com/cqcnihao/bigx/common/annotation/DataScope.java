package com.cqcnihao.bigx.common.annotation;


import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
public @interface DataScope {

    DataScopeType value() default DataScopeType.DEPT_ID;

    /** 部门维度过滤列（DEPT 场景） */
    String column() default "dept_id";

    /** 本人维度过滤列（SELF 场景），业务表常用 create_by */
    String selfColumn() default "user_id";
}
