package com.cqcnihao.bigx.web.common.external;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.NestedExceptionUtils;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.util.AntPathMatcher;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/**
 * 外来资源白名单注册表。
 * <p>
 * 从 {@code sys_external_resource} 读取本服务（{@code spring.application.name}）生效的规则，
 * 内存快照供第①拦截器复用。外来资源一律要求登录，规则按 {@code auth_mode} 分两态：
 * <ul>
 *   <li>{@code LOGIN} —— 仅需登录</li>
 *   <li>{@code PERM} —— 登录 + 指定权限（{@code permission_code} 必填）</li>
 * </ul>
 * <p>
 * 失败安全：查询异常时优先沿用上次快照；<b>首次即失败 / 表内无本服务记录 → 不放行任何外来资源</b>
 * （fail-closed，无配置兜底）。
 */
public class ExternalResourceRegistry {

    private static final Logger log = LoggerFactory.getLogger(ExternalResourceRegistry.class);

    private static final String QUERY_SQL =
            "SELECT path_patterns, auth_mode, permission_code FROM sys_external_resource "
                    + "WHERE enabled = 1 AND (target_service = ? OR target_service = '*')";

    /** 整站放行会让鉴权形同虚设，直接拒绝 */
    private static final Set<String> FORBIDDEN_PATTERNS = Set.of("/**", "/*");

    /** 已告警过的未知 auth_mode，避免刷新线程每 30s 重复刷屏 */
    private static final Set<String> WARNED_MODES = ConcurrentHashMap.newKeySet();

    /**
     * 鉴权模式：外来资源<b>一律要求登录</b>，{@code PERM} 额外要求 {@code permission_code}。
     * <p>
     * 历史值 {@code ANON}（匿名放行）已下线：与"只有具备权限的人才能访问"的目标冲突，
     * 且第②层拦截器天然要求登录，无法真正匿名。读到 {@code ANON} 时按 {@code LOGIN} 处理。
     */
    public enum AuthMode {
        LOGIN, PERM;

        static AuthMode parse(String value) {
            if (value == null) {
                return LOGIN;
            }
            return "PERM".equalsIgnoreCase(value.trim()) ? PERM : LOGIN;
        }
    }

    /** 一条生效规则：路径模式 + 鉴权模式 + 权限码 */
    public record Rule(String pattern, AuthMode mode, String permission) {
    }

    private final String serviceName;
    private final ExternalResourceProperties properties;
    private final ObjectProvider<JdbcTemplate> jdbcProvider;
    private final AntPathMatcher pathMatcher = new AntPathMatcher();
    private final AtomicReference<List<Rule>> snapshot = new AtomicReference<>();
    /** 上次错误标识，用于去重：同一错误只 WARN 一次，避免定时刷新刷屏 */
    private volatile String lastError;

    private ScheduledExecutorService executor;

    public ExternalResourceRegistry(String serviceName,
                                    ExternalResourceProperties properties,
                                    ObjectProvider<JdbcTemplate> jdbcProvider) {
        this.serviceName = serviceName;
        this.properties = properties;
        this.jdbcProvider = jdbcProvider;
    }

    @PostConstruct
    public void start() {
        refresh();
        if (properties.getRefreshSeconds() > 0) {
            executor = Executors.newSingleThreadScheduledExecutor(r -> {
                Thread t = new Thread(r, "external-resource-refresh");
                t.setDaemon(true);
                return t;
            });
            executor.scheduleWithFixedDelay(this::refresh,
                    properties.getRefreshSeconds(), properties.getRefreshSeconds(), TimeUnit.SECONDS);
        }
    }

    @PreDestroy
    public void stop() {
        if (executor != null) {
            executor.shutdownNow();
        }
    }

    /** 当前生效规则（永不返回 null；未加载时同步加载一次）。 */
    private List<Rule> rules() {
        List<Rule> current = snapshot.get();
        return current != null ? current : refresh();
    }

    /** 命中给定路径的规则（按模式长度倒序，取最具体的一条）；未命中返回 null。 */
    public Rule match(String path) {
        if (path == null) {
            return null;
        }
        for (Rule rule : rules()) {
            if (pathMatcher.match(rule.pattern(), path)) {
                return rule;
            }
        }
        return null;
    }

    /**
     * 重新加载快照。
     * <p>
     * 一律 <b>fail-closed</b>：表存在但无本服务记录 → 不放行任何外来资源（避免"删行不生效"）；
     * 查询失败 → 优先沿用上次快照，首次即失败同样不放行（无配置兜底）。
     */
    public synchronized List<Rule> refresh() {
        List<Rule> loaded = null;
        JdbcTemplate jdbcTemplate = jdbcProvider.getIfAvailable();
        if (jdbcTemplate == null) {
            warnOnce("no-jdbc", "无 JdbcTemplate，外来资源一律不放行", null);
        } else {
            try {
                loaded = queryRules(jdbcTemplate);
                lastError = null;
            } catch (Exception e) {
                String message = mostSpecificMessage(e);
                warnOnce(message, message, e);
            }
        }

        if (loaded == null) {
            // 查询失败：优先沿用上次快照；首次即失败则不放行任何外来资源（fail-closed）
            List<Rule> lastSnapshot = snapshot.get();
            if (lastSnapshot != null) {
                return lastSnapshot;
            }
            loaded = List.of();
        }

        List<Rule> result = List.copyOf(loaded);
        List<Rule> previous = snapshot.getAndSet(result);
        // 仅在规则真正变化时输出，避免刷新线程每 30s 打一条相同日志
        if (!result.equals(previous)) {
            if (result.isEmpty()) {
                log.info("[external-resource] {} 无生效规则（表无记录或全部被过滤），外来资源一律不放行", serviceName);
            } else {
                log.info("[external-resource] {} 生效规则 {} 条: {}", serviceName, result.size(), result);
            }
        }
        return result;
    }

    private List<Rule> queryRules(JdbcTemplate jdbcTemplate) {
        List<String[]> rows = jdbcTemplate.query(QUERY_SQL, (rs, rowNum) -> new String[]{
                rs.getString("path_patterns"),
                rs.getString("auth_mode"),
                rs.getString("permission_code")
        }, serviceName);
        return expand(rows);
    }

    /** 同一错误标识只提示一次（堆栈降 DEBUG），避免定时刷新刷屏。 */
    private void warnOnce(String key, String message, Exception error) {
        if (key.equals(lastError)) {
            return;
        }
        lastError = key;
        if (error == null) {
            log.info("[external-resource] {}", message);
            return;
        }
        log.warn("[external-resource] 读取白名单失败（{}），{}；堆栈见 DEBUG",
                message,
                snapshot.get() == null ? "本次不放行任何外来资源（fail-closed）" : "沿用上次快照");
        log.debug("[external-resource] 读取白名单失败详情", error);
    }

    private String mostSpecificMessage(Exception error) {
        return String.valueOf(NestedExceptionUtils.getMostSpecificCause(error).getMessage());
    }

    /**
     * 未知 auth_mode（既非 LOGIN 也非 PERM，如拼写错误的 PERMM）按 LOGIN 处理并只告警一次。
     * <p>
     * 不静默处理的原因：把 PERM 写错会悄悄丢掉权限校验，必须让人看见。
     */
    private void warnUnknownMode(String rawMode, String pattern) {
        if (rawMode == null) {
            return;
        }
        String normalized = rawMode.trim().toUpperCase(Locale.ROOT);
        if (normalized.isEmpty() || "LOGIN".equals(normalized) || "PERM".equals(normalized)) {
            return;
        }
        if (WARNED_MODES.add(normalized)) {
            log.warn("[external-resource] 未知 auth_mode='{}'（仅支持 LOGIN/PERM），按 LOGIN 处理: {}",
                    rawMode.trim(), pattern);
        }
    }

    private List<Rule> expand(List<String[]> rows) {
        Set<String> seen = new LinkedHashSet<>();
        List<Rule> rules = new ArrayList<>();
        for (String[] row : rows) {
            String rawPatterns = row[0];
            AuthMode mode = AuthMode.parse(row[1]);
            warnUnknownMode(row[1], rawPatterns);
            String permission = row[2];
            if (mode == AuthMode.PERM && (permission == null || permission.isBlank())) {
                log.error("[external-resource] PERM 规则缺少 permission_code，已忽略: {}", rawPatterns);
                continue;
            }
            if (rawPatterns == null) {
                continue;
            }
            for (String raw : rawPatterns.split(",")) {
                String pattern = raw.trim();
                if (pattern.isEmpty()) {
                    continue;
                }
                if (!pattern.startsWith("/") || FORBIDDEN_PATTERNS.contains(pattern)) {
                    log.error("[external-resource] 忽略非法放行模式（禁止整站放行）: {}", pattern);
                    continue;
                }
                String key = mode + "|" + pattern + "|" + (permission == null ? "" : permission);
                if (seen.add(key)) {
                    rules.add(new Rule(pattern, mode, permission));
                }
            }
        }
        // 路径越长越具体，优先匹配
        rules.sort(Comparator.comparingInt((Rule rule) -> rule.pattern().length()).reversed());
        return rules;
    }
}
