package com.cqcnihao.bigx.web.common.datasource;

import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.core.annotation.Order;

import java.lang.reflect.Method;

@Slf4j
@Aspect
@Order(-1)
public class DynamicDataSourceAspect {

    @Around("@within(com.cqcnihao.bigx.web.common.datasource.DS) "
            + "|| @annotation(com.cqcnihao.bigx.web.common.datasource.DS) "
            + "|| execution(* com.cqcnihao.bigx..mapper..*.*(..))")
    public Object around(ProceedingJoinPoint pjp) throws Throwable {
        MethodSignature sig = (MethodSignature) pjp.getSignature();
        Method method = sig.getMethod();
        String className = method.getDeclaringClass().getName();
        String methodName = method.getName();

        DS ds = method.getAnnotation(DS.class);
        if (ds == null) {
            ds = findDsOnClass(method.getDeclaringClass());
        }
        if (ds == null) {
            ds = findDsOnClass(pjp.getThis().getClass());
        }

        log.debug("[DynamicDataSourceAspect] >>> {}.{}, methodAnno={}, classAnno={}, foundDs={}",
                className, methodName,
                method.getAnnotation(DS.class),
                method.getDeclaringClass().getAnnotation(DS.class),
                ds != null ? ds.value() : "NULL");

        if (ds != null) {
            DynamicDataSourceContextHolder.setDataSource(ds.value());
        }
        try {
            return pjp.proceed();
        } finally {
            if (ds != null) {
                DynamicDataSourceContextHolder.clearDataSource();
            }
        }
    }

    private DS findDsOnClass(Class<?> clazz) {
        Class<?> c = clazz;
        while (c != null && c != Object.class) {
            DS ds = c.getAnnotation(DS.class);
            if (ds != null) return ds;
            for (Class<?> iface : c.getInterfaces()) {
                ds = iface.getAnnotation(DS.class);
                if (ds != null) return ds;
            }
            c = c.getSuperclass();
        }
        return null;
    }
}