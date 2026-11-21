package com.cqcnihao.bigx.quartz.job;

import com.cqcnihao.bigx.quartz.entity.ScheduledExecutionLog;
import com.cqcnihao.bigx.quartz.service.impl.ScheduledTaskServiceImpl;
import lombok.extern.slf4j.Slf4j;
import org.quartz.Job;
import org.quartz.JobDataMap;
import org.quartz.JobExecutionContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.stereotype.Component;

import java.lang.reflect.Method;
import java.time.LocalDateTime;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Slf4j
@Component
public class SpringReflectJob implements Job {

    @Autowired
    protected ApplicationContext applicationContext;

    @Autowired
    protected ScheduledTaskServiceImpl taskService;

    private static final Pattern TARGET_PATTERN = Pattern.compile(
            "^([\\w.]+)#(\\w+)\\((.*)\\)$");

    @Override
    public void execute(JobExecutionContext context) {
        JobDataMap dataMap = context.getMergedJobDataMap();
        Long taskId = dataMap.getLong("taskId");
        String jobName = dataMap.getString("jobName");
        String jobGroup = dataMap.getString("jobGroup");
        String invokeTarget = dataMap.getString("invokeTarget");
        String cronExpression = dataMap.getString("cronExpression");

        ScheduledExecutionLog execLog = new ScheduledExecutionLog();
        execLog.setTaskId(taskId);
        execLog.setJobName(jobName);
        execLog.setJobGroup(jobGroup);
        execLog.setInvokeTarget(invokeTarget);
        execLog.setCronExpression(cronExpression);
        execLog.setTriggerType("SCHEDULED");
        execLog.setStartTime(LocalDateTime.now());

        long startNanos = System.nanoTime();
        try {
            invoke(invokeTarget);
            execLog.setStatus(1);
            log.info("定时任务执行成功 {}#{} -> {}", jobGroup, jobName, invokeTarget);
        } catch (Exception e) {
            execLog.setStatus(0);
            execLog.setErrorMessage(truncate(e.toString(), 2000));
            log.error("定时任务执行失败 {}#{} -> {}: {}", jobGroup, jobName, invokeTarget, e.getMessage(), e);
        } finally {
            execLog.setEndTime(LocalDateTime.now());
            execLog.setDurationMs((System.nanoTime() - startNanos) / 1_000_000L);
            if (taskService != null) {
                taskService.recordExecution(execLog);
            } else {
                log.warn("taskService 未注入，跳过执行日志落库 taskId={}", taskId);
            }
        }
    }

    protected void invoke(String invokeTarget) throws Exception {
        if (invokeTarget == null || invokeTarget.isBlank()) {
            throw new IllegalArgumentException("invokeTarget 不能为空");
        }
        Matcher matcher = TARGET_PATTERN.matcher(invokeTarget.trim());
        if (!matcher.matches()) {
            throw new IllegalArgumentException("invokeTarget 格式错误，应为 'beanName#method(args)'，实际: " + invokeTarget);
        }
        String beanRef = matcher.group(1);
        String methodName = matcher.group(2);
        String argsStr = matcher.group(3);

        Object bean = resolveBean(beanRef);
        Object[] args = parseArgs(argsStr);
        Method method = findMethod(bean.getClass(), methodName, args);
        method.setAccessible(true);
        method.invoke(bean, args);
    }

    private Object resolveBean(String beanRef) {
        if (beanRef.contains(".")) {
            try {
                Class<?> clazz = Class.forName(beanRef);
                return applicationContext.getBean(clazz);
            } catch (ClassNotFoundException e) {
                throw new IllegalArgumentException("类不存在: " + beanRef);
            }
        }
        if (applicationContext.containsBean(beanRef)) {
            return applicationContext.getBean(beanRef);
        }
        String lowerFirst = Character.toLowerCase(beanRef.charAt(0)) + beanRef.substring(1);
        if (applicationContext.containsBean(lowerFirst)) {
            return applicationContext.getBean(lowerFirst);
        }
        throw new IllegalArgumentException("找不到 Bean: " + beanRef);
    }

    private Object[] parseArgs(String argsStr) {
        if (argsStr == null || argsStr.isBlank()) {
            return new Object[0];
        }
        String[] parts = argsStr.split(",");
        Object[] args = new Object[parts.length];
        for (int i = 0; i < parts.length; i++) {
            args[i] = coerce(parts[i].trim());
        }
        return args;
    }

    private Object coerce(String raw) {
        if (raw == null || raw.equalsIgnoreCase("null")) {
            return null;
        }
        if (raw.startsWith("\"") && raw.endsWith("\"") && raw.length() >= 2) {
            return raw.substring(1, raw.length() - 1);
        }
        if (raw.startsWith("'") && raw.endsWith("'") && raw.length() >= 2) {
            return raw.substring(1, raw.length() - 1);
        }
        try {
            if (raw.matches("-?\\d+")) {
                long l = Long.parseLong(raw);
                if (l >= Integer.MIN_VALUE && l <= Integer.MAX_VALUE) {
                    return (int) l;
                }
                return l;
            }
        } catch (NumberFormatException ignored) {
        }
        if (raw.matches("-?\\d+\\.\\d+")) {
            return Double.parseDouble(raw);
        }
        if (raw.equalsIgnoreCase("true")) {
            return Boolean.TRUE;
        }
        if (raw.equalsIgnoreCase("false")) {
            return Boolean.FALSE;
        }
        return raw;
    }

    private Method findMethod(Class<?> clazz, String methodName, Object[] args) throws NoSuchMethodException {
        Method[] methods = clazz.getMethods();
        Method candidate = null;
        for (Method m : methods) {
            if (!m.getName().equals(methodName)) {
                continue;
            }
            if (m.getParameterCount() != args.length) {
                continue;
            }
            if (candidate == null) {
                candidate = m;
            } else {
                Class<?>[] paramTypes = m.getParameterTypes();
                Class<?>[] existingTypes = candidate.getParameterTypes();
                boolean moreSpecific = true;
                for (int i = 0; i < paramTypes.length; i++) {
                    if (!moreSpecific(paramTypes[i], existingTypes[i])) {
                        moreSpecific = false;
                        break;
                    }
                }
                if (moreSpecific) {
                    candidate = m;
                }
            }
        }
        if (candidate == null) {
            throw new NoSuchMethodException(clazz.getName() + "." + methodName);
        }
        return candidate;
    }

    private boolean moreSpecific(Class<?> a, Class<?> b) {
        if (a == b) return false;
        return b.isAssignableFrom(a);
    }

    private static String truncate(String s, int max) {
        if (s == null) return null;
        return s.length() <= max ? s : s.substring(0, max);
    }
}