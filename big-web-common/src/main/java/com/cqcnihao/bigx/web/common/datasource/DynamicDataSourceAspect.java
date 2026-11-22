package com.cqcnihao.bigx.web.common.datasource;

import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.core.annotation.Order;

import java.lang.reflect.Method;

@Aspect
@Order(-1)
public class DynamicDataSourceAspect {

    @Around("@within(com.cqcnihao.bigx.web.common.datasource.DS) || @annotation(com.cqcnihao.bigx.web.common.datasource.DS)")
    public Object around(ProceedingJoinPoint pjp) throws Throwable {
        MethodSignature sig = (MethodSignature) pjp.getSignature();
        Method method = sig.getMethod();

        DS ds = method.getAnnotation(DS.class);
        if (ds == null) {
            ds = findDsOnClass(method.getDeclaringClass());
        }
        if (ds == null) {
            ds = findDsOnClass(pjp.getThis().getClass());
        }

        if (ds != null) {
            DynamicDataSourceContextHolder.setDataSource(ds.value());
        }
        try {
            return pjp.proceed();
        } finally {
            DynamicDataSourceContextHolder.clearDataSource();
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