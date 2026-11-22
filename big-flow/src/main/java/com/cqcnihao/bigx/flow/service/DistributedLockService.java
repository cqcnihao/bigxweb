package com.cqcnihao.bigx.flow.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/**
 * 分布式锁服务
 * <p>
 * 基于 Redis SETNX 实现的分布式锁，用于防止并发审批冲突。
 * 典型场景：同一任务被多人同时审批时，保证只有一个请求成功。
 *
 * @author bigweb
 */
@Slf4j
@Service
public class DistributedLockService {

    @Autowired
    private StringRedisTemplate redisTemplate;

    private static final String LOCK_PREFIX = "flow:lock:";
    private static final long DEFAULT_TIMEOUT_SECONDS = 30;

    /**
     * 尝试获取锁
     *
     * @param lockKey 锁标识
     * @return 锁的持有 token（释放锁时需要），获取失败返回 null
     */
    public String tryLock(String lockKey) {
        return tryLock(lockKey, DEFAULT_TIMEOUT_SECONDS);
    }

    /**
     * 尝试获取锁（自定义超时）
     */
    public String tryLock(String lockKey, long timeoutSeconds) {
        String key = LOCK_PREFIX + lockKey;
        String token = String.valueOf(System.currentTimeMillis());

        Boolean acquired = redisTemplate.opsForValue()
                .setIfAbsent(key, token, timeoutSeconds, TimeUnit.SECONDS);

        if (Boolean.TRUE.equals(acquired)) {
            log.debug("获取分布式锁成功: key={}", lockKey);
            return token;
        }

        log.debug("获取分布式锁失败: key={}", lockKey);
        return null;
    }

    /**
     * 释放锁
     */
    public boolean unlock(String lockKey, String token) {
        String key = LOCK_PREFIX + lockKey;
        String currentValue = redisTemplate.opsForValue().get(key);

        // 只有持有者才能释放
        if (token != null && token.equals(currentValue)) {
            Boolean deleted = redisTemplate.delete(key);
            log.debug("释放分布式锁: key={}, result={}", lockKey, deleted);
            return Boolean.TRUE.equals(deleted);
        }

        log.debug("释放分布式锁失败（非持有者）: key={}", lockKey);
        return false;
    }

    /**
     * 带锁执行（自动获取/释放）
     *
     * @param lockKey 锁标识
     * @param action  执行逻辑
     * @return 执行结果
     */
    public <T> T executeWithLock(String lockKey, Supplier<T> action) {
        String token = tryLock(lockKey);
        if (token == null) {
            throw new IllegalStateException("获取分布式锁失败: " + lockKey);
        }
        try {
            return action.get();
        } finally {
            unlock(lockKey, token);
        }
    }
}
