package com.cqcnihao.bigx.flowjet.demo.client;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/** 业务端示例：端口 9770，接收服务端推送的审批状态变更。 */
@SpringBootApplication
public class FlowJetClientDemoApplication {

    public static void main(String[] args) {
        SpringApplication.run(FlowJetClientDemoApplication.class, args);
    }
}
