package com.cqcnihao.bigx.web.common.service;

import com.cqcnihao.bigx.common.auth.AuthStpInterface;
import com.cqcnihao.bigx.web.common.datasource.AuthScopeJdbc;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * sa-token 角色/权限码装配。
 * 通过 AuthScopeJdbc 直连 auth 库（不走 @DS：事务内 ThreadLocal 切库无效）。
 * 加 60s TTL 缓存：sa-token 注解/角色校验高频触发，范围数据变更频率极低，
 * 空结果也缓存防穿透；权限调整后最多延迟 60s 生效（与数据权限过滤口径一致）。
 */
@Slf4j
@Component
public class SaTokenPermissionLoader implements AuthStpInterface {

    private static final long CACHE_TTL_MS = 60_000L;
    private static final int CACHE_MAX_ENTRIES = 10_000;
    private static final Map<Long, CacheEntry> ROLE_CACHE = new ConcurrentHashMap<>();
    private static final Map<Long, CacheEntry> PERM_CACHE = new ConcurrentHashMap<>();

    /** 缓存条目：value 可为 null（无角色/无权限用户，缓存空值防穿透） */
    private record CacheEntry(Object value, long cachedAt) {
    }

    @SuppressWarnings("unchecked")
    private static List<String> cached(Map<Long, CacheEntry> cache, Long userId, Supplier loader) {
        CacheEntry e = cache.get(userId);
        if (e != null && System.currentTimeMillis() - e.cachedAt() < CACHE_TTL_MS) {
            return (List<String>) e.value();
        }
        List<String> v = loader.get();
        if (cache.size() >= CACHE_MAX_ENTRIES) {
            cache.clear(); // 简单保护：超限整体清空重新惰性加载
        }
        cache.put(userId, new CacheEntry(v, System.currentTimeMillis()));
        return v;
    }

    @FunctionalInterface
    private interface Supplier {
        List<String> get();
    }

    @Override
    public List<String> loadRoles(Long userId) {
        if (userId == null) return Collections.emptyList();
        List<String> roles = cached(ROLE_CACHE, userId, () -> {
            List<String> r = AuthScopeJdbc.queryRoleCodes(userId);
            return r != null ? r : Collections.emptyList();
        });
        return roles != null ? roles : Collections.emptyList();
    }

    @Override
    public List<String> loadPermissions(Long userId) {
        if (userId == null) return Collections.emptyList();
        List<String> perms = cached(PERM_CACHE, userId, () -> {
            List<String> p = AuthScopeJdbc.queryPermissionCodes(userId);
            return p != null ? p : Collections.emptyList();
        });
        return perms != null ? perms : Collections.emptyList();
    }
}
