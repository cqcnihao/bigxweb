package com.cqcnihao.bigx.quartz.demo;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

@Slf4j
@Component
public class DemoTaskBean2 {

    public void helloWorld() {
        log.info("[DemoTaskBean] helloWorld triggered at {}", LocalDateTime.now());
    }

    public void ping(String name, int count) {
        log.info("[DemoTaskBean] ping name={}, count={} at {}", name, count, LocalDateTime.now());
    }
}