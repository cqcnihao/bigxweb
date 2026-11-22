package com.cqcnihao.bigx.web.common.datasource;

import com.alibaba.druid.pool.DruidDataSource;
import com.baomidou.mybatisplus.autoconfigure.MybatisPlusAutoConfiguration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.util.StringUtils;

import javax.sql.DataSource;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

@AutoConfiguration(before = MybatisPlusAutoConfiguration.class)
@EnableConfigurationProperties(DynamicDataSourceProperties.class)
@Import(DynamicDataSourceAspect.class)
public class DynamicDataSourceAutoConfiguration {

    private static final Logger log = LoggerFactory.getLogger(DynamicDataSourceAutoConfiguration.class);

    @Bean
    @ConditionalOnMissingBean
    public DataSource dynamicDataSource(DynamicDataSourceProperties props) {

        Map<String, DataSource> targetDataSources = new LinkedHashMap<>();
        Map<String, Map<String, Object>> children = props.getDatasource();

        if (children == null || children.isEmpty()) {
            throw new IllegalStateException("spring.datasource.dynamic.datasource 涓嬫病鏈夐厤缃换浣曟暟鎹簮");
        }

        for (Map.Entry<String, Map<String, Object>> entry : children.entrySet()) {
            String key = entry.getKey();
            Map<String, Object> dsProps = entry.getValue();

            String type = (String) dsProps.remove("type");
            if (!StringUtils.hasText(type) || type.contains("DruidDataSource")) {
                DruidDataSource ds = new DruidDataSource();
                applyDruidDefaults(ds, props.getDruid());
                applyProperties(ds, dsProps);
                ds.setName(key);
                try {
                    ds.init();
                } catch (Exception e) {
                    throw new IllegalStateException("数据源[" + type + "] 初始化失败, 数据源名称[" + key + "] 初始化失败", e);
                }
                targetDataSources.put(key, ds);
            } else {
                throw new IllegalStateException("不支持的数据库类型 type=" + type);
            }
            log.info("[DynamicDataSource] 数据源{}: {}", type, key);
        }

        String primary = props.getPrimary();
        if (!StringUtils.hasText(primary)) {
            primary = children.keySet().iterator().next();
        }
        if (!targetDataSources.containsKey(primary)) {
            throw new IllegalStateException("primary 不存在[" + primary + "]");
        }

        DynamicRoutingDataSource routing = new DynamicRoutingDataSource();
        routing.setDefaultTargetDataSource(targetDataSources.get(primary));
        routing.setTargetDataSources(new HashMap<>(targetDataSources));
        routing.afterPropertiesSet();

        log.info("[DynamicDataSource]  primary={}, {} 个数据源", primary, targetDataSources.size());
        return routing;
    }

    private void applyDruidDefaults(DruidDataSource ds, Map<String, Object> defaults) {
        if (defaults == null || defaults.isEmpty()) {
            return;
        }
        Map<String, Object> filtered = new HashMap<>(defaults);
        filtered.remove("stat-view-servlet");
        filtered.remove("web-stat-filter");
        filtered.remove("filter");
        applyProperties(ds, filtered);
    }

    private void applyProperties(Object target, Map<String, Object> props) {
        if (props == null || props.isEmpty()) {
            return;
        }
        Map<String, Method> setters = findSetters(target.getClass());
        for (Map.Entry<String, Object> entry : props.entrySet()) {
            String camel = kebabToCamel(entry.getKey());
            Method setter = setters.get(camel);
            if (setter == null) {
                setter = setters.get(entry.getKey());
            }
            if (setter != null) {
                try {
                    Object value = convertValue(entry.getValue(), setter.getParameterTypes()[0]);
                    setter.invoke(target, value);
                } catch (Exception e) {
                    log.warn("[DynamicDataSource] 数据源{}.{} 失败: {}",
                            target.getClass().getSimpleName(), entry.getKey(), e.getMessage());
                }
            }
        }
    }

    private static Map<String, Method> findSetters(Class<?> clazz) {
        Map<String, Method> setters = new HashMap<>();
        for (Method m : clazz.getMethods()) {
            if (m.getName().startsWith("set") && m.getParameterCount() == 1) {
                String prop = Character.toLowerCase(m.getName().charAt(3)) + m.getName().substring(4);
                setters.put(prop, m);
            }
        }
        return setters;
    }

    private static String kebabToCamel(String kebab) {
        if (kebab == null || !kebab.contains("-")) {
            return kebab;
        }
        StringBuilder sb = new StringBuilder();
        boolean upper = false;
        for (int i = 0; i < kebab.length(); i++) {
            char c = kebab.charAt(i);
            if (c == '-') {
                upper = true;
            } else if (upper) {
                sb.append(Character.toUpperCase(c));
                upper = false;
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    private Object convertValue(Object value, Class<?> targetType) {
        if (value == null) return null;
        if (targetType.isInstance(value)) return value;

        String str = value.toString();
        if (targetType == String.class) return str;
        if (targetType == int.class || targetType == Integer.class) return Integer.parseInt(str);
        if (targetType == long.class || targetType == Long.class) return Long.parseLong(str);
        if (targetType == boolean.class || targetType == Boolean.class) return Boolean.parseBoolean(str);
        if (targetType == double.class || targetType == Double.class) return Double.parseDouble(str);
        if (targetType == float.class || targetType == Float.class) return Float.parseFloat(str);
        if (targetType == short.class || targetType == Short.class) return Short.parseShort(str);
        if (targetType.isEnum()) return Enum.valueOf((Class<Enum>) targetType, str);
        return value;
    }
}