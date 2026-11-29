package com.cqcnihao.bigx.web.common.service;

import com.cqcnihao.bigx.common.auth.AuthStpInterface;
import com.cqcnihao.bigx.web.common.datasource.AuthScopeJdbc;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.List;

/**
 * sa-token 角色/权限码装配。
 * 通过 AuthScopeJdbc 直连 auth 库（不走 @DS：事务内 ThreadLocal 切库无效）。
 */
@Slf4j
@Component
public class SaTokenPermissionLoader implements AuthStpInterface {

    @Override
    public List<String> loadRoles(Long userId) {
        if (userId == null) return Collections.emptyList();
        List<String> roles = AuthScopeJdbc.queryRoleCodes(userId);
        return roles != null ? roles : Collections.emptyList();
    }

    @Override
    public List<String> loadPermissions(Long userId) {
        if (userId == null) return Collections.emptyList();
        List<String> perms = AuthScopeJdbc.queryPermissionCodes(userId);
        return perms != null ? perms : Collections.emptyList();
    }
}
