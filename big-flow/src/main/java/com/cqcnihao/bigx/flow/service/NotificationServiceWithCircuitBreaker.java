package com.cqcnihao.bigx.flow.service;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.timelimiter.annotation.TimeLimiter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.concurrent.CompletableFuture;

/**
 * 通知服务（带熔断降级）
 * 
 * @author bigweb
 */
@Slf4j
@Service
public class NotificationServiceWithCircuitBreaker {

    /**
     * 发送邮件（带熔断保护）
     * 
     * @param to 收件人
     * @param subject 主题
     * @param content 内容
     */
    @CircuitBreaker(name = "emailService", fallbackMethod = "sendEmailFallback")
    @TimeLimiter(name = "externalApi")
    public void sendEmail(String to, String subject, String content) {
        log.info("发送邮件: to={}, subject={}", to, subject);
        
        // 模拟邮件发送（实际应调用邮件服务）
        try {
            // 这里应该调用真实的邮件服务
            // emailClient.send(to, subject, content);
            Thread.sleep(100); // 模拟网络延迟
        } catch (Exception e) {
            log.error("邮件发送失败: to={}", to, e);
            throw new RuntimeException("邮件发送失败", e);
        }
    }

    /**
     * 邮件发送降级方法
     */
    public void sendEmailFallback(String to, String subject, String content, Throwable throwable) {
        log.warn("邮件服务不可用，降级处理: to={}, error={}", to, throwable.getMessage());
        
        // 降级策略：
        // 1. 记录到数据库，稍后重试
        // 2. 发送到消息队列
        // 3. 返回成功（不阻塞主流程）
        
        // 示例：记录到待发送队列
        saveToRetryQueue(to, subject, content);
    }

    /**
     * 发送短信（带熔断保护）
     */
    @CircuitBreaker(name = "smsService", fallbackMethod = "sendSmsFallback")
    @TimeLimiter(name = "externalApi")
    public void sendSms(String phone, String message) {
        log.info("发送短信: phone={}", phone);
        
        try {
            // smsClient.send(phone, message);
            Thread.sleep(100);
        } catch (Exception e) {
            log.error("短信发送失败: phone={}", phone, e);
            throw new RuntimeException("短信发送失败", e);
        }
    }

    /**
     * 短信发送降级方法
     */
    public void sendSmsFallback(String phone, String message, Throwable throwable) {
        log.warn("短信服务不可用，降级处理: phone={}, error={}", phone, throwable.getMessage());
        
        // 降级策略：记录到重试队列
        saveSmsToRetryQueue(phone, message);
    }

    /**
     * 异步发送通知（不阻塞主流程）
     */
    @CircuitBreaker(name = "emailService", fallbackMethod = "sendAsyncEmailFallback")
    public CompletableFuture<Void> sendAsyncEmail(String to, String subject, String content) {
        return CompletableFuture.runAsync(() -> {
            sendEmail(to, subject, content);
        });
    }

    /**
     * 异步邮件降级方法
     */
    public CompletableFuture<Void> sendAsyncEmailFallback(String to, String subject, String content, Throwable throwable) {
        log.warn("异步邮件发送失败，降级处理: to={}", to);
        saveToRetryQueue(to, subject, content);
        return CompletableFuture.completedFuture(null);
    }

    /**
     * 保存到重试队列
     */
    private void saveToRetryQueue(String to, String subject, String content) {
        // 使用Redis或数据库保存失败的通知，稍后重试
        try {
            // 方案1：保存到数据库（推荐）
            // notificationRetryMapper.insert(new NotificationRetry(...));
            
            // 方案2：使用Redis缓存（快速但可能丢失）
            // redisTemplate.opsForList().leftPush("notification:retry:email", json);
            
            // 方案3：发送到消息队列（可靠但复杂）
            // rabbitTemplate.convertAndSend("notification.retry", message);
            
            log.info("邮件已加入重试队列: to={}, subject={}", to, subject);
        } catch (Exception e) {
            log.error("保存重试队列失败: to={}", to, e);
        }
    }

    /**
     * 保存短信到重试队列
     */
    private void saveSmsToRetryQueue(String phone, String message) {
        // 使用Redis或数据库保存失败的短信，稍后重试
        try {
            // 方案1：保存到数据库（推荐）
            // smsRetryMapper.insert(new SmsRetry(...));
            
            // 方案2：使用Redis缓存（快速但可能丢失）
            // redisTemplate.opsForList().leftPush("notification:retry:sms", json);
            
            // 方案3：发送到消息队列（可靠但复杂）
            // rabbitTemplate.convertAndSend("sms.retry", message);
            
            log.info("短信已加入重试队列: phone={}", phone);
        } catch (Exception e) {
            log.error("保存短信重试队列失败: phone={}", phone, e);
        }
    }
}
