package com.cqcnihao.bigx.quartz;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

@SpringBootApplication(scanBasePackages = {
        "com.cqcnihao.bigx.quartz",
        "com.cqcnihao.bigx.common",
        "com.cqcnihao.bigx.encrypt",
        "com.cqcnihao.bigx.web.common"
})
@MapperScan("com.cqcnihao.bigx.quartz.mapper")
@EnableDiscoveryClient
public class QuartzApplication {
    public static void main(String[] args) {
        SpringApplication.run(QuartzApplication.class, args);
    }
}