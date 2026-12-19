package com.cqcnihao.bigx.flowjet.server.support;

import com.cqcnihao.bigx.flowjet.common.FlowUser;
import com.cqcnihao.bigx.flowjet.common.FlowUserContext;

/** 全项目唯一的当前用户解析入口：请求头身份与 Supplier 身份冲突时直接拒绝，避免各模块取到不同用户。 */
public final class JetIdentityResolver {

    private JetIdentityResolver() {}

    public static String currentUserId() {
        String header = clean(JetIdentity.current() == null ? null : JetIdentity.current().userId());
        FlowUser user = FlowUserContext.get();
        String supplier = clean(user == null ? null : user.idAsString());
        if (header != null && supplier != null && !header.equals(supplier)) {
            throw new JetException("409", "身份冲突：请求头用户与 Supplier 用户不一致");
        }
        return header != null ? header : supplier;
    }

    private static String clean(String value) {
        return value == null || value.isBlank() ? null : value;
    }
}
