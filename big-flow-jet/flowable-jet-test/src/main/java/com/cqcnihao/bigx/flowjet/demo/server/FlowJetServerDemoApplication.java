package com.cqcnihao.bigx.flowjet.demo.server;

import com.cqcnihao.bigx.flowjet.common.FlowUser;
import com.cqcnihao.bigx.flowjet.common.FlowUserContext;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

import java.util.function.Supplier;

/** 服务端示例：端口 9040，直接暴露 42 个 /flow_jet/** REST 接口。 */
@SpringBootApplication
public class FlowJetServerDemoApplication {

    public static void main(String[] args) {
        SpringApplication.run(FlowJetServerDemoApplication.class, args);
    }

    /**
     * 当前用户 SPI（对齐上游「注册 Supplier&lt;FlowUser&gt; Bean」契约）。
     * 这里用 FlowUserContext::get —— 身份头开启时透传，关闭时返回 null，
     * 由 body 的 userId 兜底，不破坏演示的多用户切换。
     * 接入方接自己的登录体系时改成从 SecurityContext / JWT 取人即可。
     */
    @Bean
    public Supplier<FlowUser> currentUser() {
        return FlowUserContext::get;
    }
}
