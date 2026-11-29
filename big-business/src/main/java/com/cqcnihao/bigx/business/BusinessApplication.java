package com.cqcnihao.bigx.business;

import org.apache.ibatis.annotations.Mapper;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

@SpringBootApplication(scanBasePackages = {
        "com.cqcnihao.bigx.business",
        "com.cqcnihao.bigx.common",
        "com.cqcnihao.bigx.web.common",
        "com.cqcnihao.bigx.encrypt"
})
// 大包扫描 + 注解过滤：注册 com.cqcnihao.bigx 前缀下所有带 @Mapper 的接口（等效通配）
// 注意：新增 Mapper 必须标注 @Mapper，否则静默漏注册
@MapperScan(basePackages = "com.cqcnihao.bigx", annotationClass = Mapper.class)
@EnableDiscoveryClient
public class BusinessApplication {
    public static void main(String[] args) {
        SpringApplication.run(BusinessApplication.class, args);
    }
}