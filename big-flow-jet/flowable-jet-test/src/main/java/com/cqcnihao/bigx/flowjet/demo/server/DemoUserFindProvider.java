package com.cqcnihao.bigx.flowjet.demo.server;

import com.cqcnihao.bigx.flowjet.common.FlowUser;
import com.cqcnihao.bigx.flowjet.core.spi.UserFindProvider;
import org.springframework.stereotype.Component;

import java.util.List;

/** 示例用户源：演示 /flow_jet/group/search_user。生产环境替换为自己的用户体系。 */
@Component
public class DemoUserFindProvider implements UserFindProvider {

    private static final List<FlowUser> USERS = List.of(
            FlowUser.builder().id(1L).username("admin").realName("管理员").tenantId("demo").build(),
            FlowUser.builder().id(2L).username("zhangsan").realName("张三").tenantId("demo").build(),
            FlowUser.builder().id(3L).username("lisi").realName("李四").tenantId("demo").build(),
            FlowUser.builder().id(4L).username("wangwu").realName("王五").tenantId("demo").build()
    );

    @Override
    public List<FlowUser> search(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return USERS;
        }
        return USERS.stream().filter(u ->
                u.getUsername().contains(keyword) || (u.getRealName() != null && u.getRealName().contains(keyword))
        ).toList();
    }
}
