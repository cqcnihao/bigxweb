package com.cqcnihao.bigx.flowjet.server.config;

import org.flowable.spring.SpringProcessEngineConfiguration;
import org.flowable.spring.boot.ProcessEngineConfigurationConfigurer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Flowable 引擎配置（对齐上游 FlowConfig 的 16 项常用开关）。
 * 采用反射按 setter 名注入，只覆盖显式配置且引擎版本存在的方法，
 * 兼容 Flowable 7.1/7.2 间 API 差异；未配置项沿用 starter 默认。
 */
@ConfigurationProperties(prefix = "flowable-jet.engine")
public class JetEngineConfiguration implements ProcessEngineConfigurationConfigurer {

    private static final Logger LOG = LoggerFactory.getLogger(JetEngineConfiguration.class);

    private Boolean databaseSchemaUpdate;
    private Boolean asyncExecutorActivate;
    private Boolean asyncHistoryExecutorActivate;
    private Boolean jobExecutorActivate;
    private String historyLevel;
    private String activityFontName;
    private String labelFontName;
    private String annotationFontName;
    private Integer processDefinitionCacheLimit;
    private Integer caseDefinitionCacheLimit;
    private Boolean enableProcessDefinitionInfoCache;
    private Boolean enableDatabaseEventLogging;
    private Boolean enableHistory;
    private Integer historyCleanupBatchSize;
    private Boolean enableGenericEventLogging;
    private Map<String, Object> custom = new HashMap<>();

    @Override
    public void configure(SpringProcessEngineConfiguration configuration) {
        Map<String, Object> values = new LinkedHashMap<>();
        put(values, "databaseSchemaUpdate", databaseSchemaUpdate == null ? null : String.valueOf(databaseSchemaUpdate));
        put(values, "asyncExecutorActivate", asyncExecutorActivate);
        put(values, "asyncHistoryExecutorActivate", asyncHistoryExecutorActivate);
        put(values, "jobExecutorActivate", jobExecutorActivate);
        put(values, "history", historyLevel);
        put(values, "activityFontName", activityFontName);
        put(values, "labelFontName", labelFontName);
        put(values, "annotationFontName", annotationFontName);
        put(values, "processDefinitionCacheLimit", processDefinitionCacheLimit);
        put(values, "caseDefinitionCacheLimit", caseDefinitionCacheLimit);
        put(values, "enableProcessDefinitionInfoCache", enableProcessDefinitionInfoCache);
        put(values, "enableDatabaseEventLogging", enableDatabaseEventLogging);
        put(values, "enableHistory", enableHistory);
        put(values, "historyCleanupBatchSize", historyCleanupBatchSize);
        put(values, "enableGenericEventLogging", enableGenericEventLogging);
        if (custom != null) {
            values.putAll(custom);
        }
        values.forEach((name, value) -> {
            if (value == null) {
                return;
            }
            String setter = "set" + Character.toUpperCase(name.charAt(0)) + name.substring(1);
            boolean applied = false;
            for (Method m : configuration.getClass().getMethods()) {
                if (!m.getName().equals(setter) || m.getParameterCount() != 1) {
                    continue;
                }
                try {
                    m.invoke(configuration, coerce(value, m.getParameterTypes()[0]));
                    applied = true;
                    break;
                } catch (Exception ignored) {
                    // 版本间参数类型不一致时跳过，不影响其它配置项
                }
            }
            if (!applied) {
                LOG.warn("[flow-jet] 引擎配置项 flowable-jet.engine.{} 在当前 Flowable 版本无对应 setter，已忽略", name);
            }
        });
    }

    private static void put(Map<String, Object> map, String key, Object value) {
        if (value != null) {
            map.put(key, value);
        }
    }

    private static Object coerce(Object value, Class<?> target) {
        if (target.isInstance(value)) {
            return value;
        }
        if (target == String.class) {
            return String.valueOf(value);
        }
        if (target == boolean.class || target == Boolean.class) {
            return Boolean.parseBoolean(String.valueOf(value));
        }
        if (target == int.class || target == Integer.class) {
            return Integer.parseInt(String.valueOf(value));
        }
        if (target == long.class || target == Long.class) {
            return Long.parseLong(String.valueOf(value));
        }
        return value;
    }

    public Boolean getDatabaseSchemaUpdate() { return databaseSchemaUpdate; }
    public void setDatabaseSchemaUpdate(Boolean v) { this.databaseSchemaUpdate = v; }
    public Boolean getAsyncExecutorActivate() { return asyncExecutorActivate; }
    public void setAsyncExecutorActivate(Boolean v) { this.asyncExecutorActivate = v; }
    public Boolean getAsyncHistoryExecutorActivate() { return asyncHistoryExecutorActivate; }
    public void setAsyncHistoryExecutorActivate(Boolean v) { this.asyncHistoryExecutorActivate = v; }
    public Boolean getJobExecutorActivate() { return jobExecutorActivate; }
    public void setJobExecutorActivate(Boolean v) { this.jobExecutorActivate = v; }
    public String getHistoryLevel() { return historyLevel; }
    public void setHistoryLevel(String v) { this.historyLevel = v; }
    public String getActivityFontName() { return activityFontName; }
    public void setActivityFontName(String v) { this.activityFontName = v; }
    public String getLabelFontName() { return labelFontName; }
    public void setLabelFontName(String v) { this.labelFontName = v; }
    public String getAnnotationFontName() { return annotationFontName; }
    public void setAnnotationFontName(String v) { this.annotationFontName = v; }
    public Integer getProcessDefinitionCacheLimit() { return processDefinitionCacheLimit; }
    public void setProcessDefinitionCacheLimit(Integer v) { this.processDefinitionCacheLimit = v; }
    public Integer getCaseDefinitionCacheLimit() { return caseDefinitionCacheLimit; }
    public void setCaseDefinitionCacheLimit(Integer v) { this.caseDefinitionCacheLimit = v; }
    public Boolean getEnableProcessDefinitionInfoCache() { return enableProcessDefinitionInfoCache; }
    public void setEnableProcessDefinitionInfoCache(Boolean v) { this.enableProcessDefinitionInfoCache = v; }
    public Boolean getEnableDatabaseEventLogging() { return enableDatabaseEventLogging; }
    public void setEnableDatabaseEventLogging(Boolean v) { this.enableDatabaseEventLogging = v; }
    public Boolean getEnableHistory() { return enableHistory; }
    public void setEnableHistory(Boolean v) { this.enableHistory = v; }
    public Integer getHistoryCleanupBatchSize() { return historyCleanupBatchSize; }
    public void setHistoryCleanupBatchSize(Integer v) { this.historyCleanupBatchSize = v; }
    public Boolean getEnableGenericEventLogging() { return enableGenericEventLogging; }
    public void setEnableGenericEventLogging(Boolean v) { this.enableGenericEventLogging = v; }
    public Map<String, Object> getCustom() { return custom; }
    public void setCustom(Map<String, Object> v) { this.custom = v; }
}
