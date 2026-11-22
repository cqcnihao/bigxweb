package com.cqcnihao.bigx.flow.config;

import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.timelimiter.TimeLimiterConfig;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

/**
 * Resilience4j 熔断降级配置
 * 
 * @author bigweb
 */
@Configuration
public class Resilience4jConfig {

    /**
     * 邮件服务熔断器配置
     */
    @Bean
    public CircuitBreakerConfig emailServiceCircuitBreakerConfig() {
        return CircuitBreakerConfig.custom()
                // 失败率阈值：50%
                .failureRateThreshold(50)
                // 滑动窗口大小：10次请求
                .slidingWindowSize(10)
                // 最小调用次数：5次（达到此数量后才开始计算失败率）
                .minimumNumberOfCalls(5)
                // 熔断器打开后，等待60秒再尝试半开
                .waitDurationInOpenState(Duration.ofSeconds(60))
                // 半开状态下允许的调用次数
                .permittedNumberOfCallsInHalfOpenState(3)
                // 自动从关闭状态转换到打开状态
                .automaticTransitionFromOpenToHalfOpenEnabled(true)
                // 记录哪些异常视为失败
                .recordExceptions(Exception.class)
                // 忽略哪些异常（不视为失败）
                .ignoreExceptions(IllegalArgumentException.class)
                .build();
    }

    /**
     * 短信服务熔断器配置
     */
    @Bean
    public CircuitBreakerConfig smsServiceCircuitBreakerConfig() {
        return CircuitBreakerConfig.custom()
                .failureRateThreshold(50)
                .slidingWindowSize(10)
                .minimumNumberOfCalls(5)
                .waitDurationInOpenState(Duration.ofSeconds(60))
                .permittedNumberOfCallsInHalfOpenState(3)
                .automaticTransitionFromOpenToHalfOpenEnabled(true)
                .recordExceptions(Exception.class)
                .build();
    }

    /**
     * Webhook 服务熔断器配置
     */
    @Bean
    public CircuitBreakerConfig webhookServiceCircuitBreakerConfig() {
        return CircuitBreakerConfig.custom()
                .failureRateThreshold(60)  // Webhook 允许更高的失败率
                .slidingWindowSize(20)
                .minimumNumberOfCalls(10)
                .waitDurationInOpenState(Duration.ofSeconds(30))  // 更短的等待时间
                .permittedNumberOfCallsInHalfOpenState(5)
                .automaticTransitionFromOpenToHalfOpenEnabled(true)
                .recordExceptions(Exception.class)
                .build();
    }

    /**
     * 外部 API 调用超时配置
     */
    @Bean
    public TimeLimiterConfig externalApiTimeLimiterConfig() {
        return TimeLimiterConfig.custom()
                // 超时时间：5秒
                .timeoutDuration(Duration.ofSeconds(5))
                // 取消运行中的任务
                .cancelRunningFuture(true)
                .build();
    }

    /**
     * 数据库查询超时配置
     */
    @Bean
    public TimeLimiterConfig databaseQueryTimeLimiterConfig() {
        return TimeLimiterConfig.custom()
                // 超时时间：10秒
                .timeoutDuration(Duration.ofSeconds(10))
                .cancelRunningFuture(true)
                .build();
    }
}
