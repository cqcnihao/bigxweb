package com.cqcnihao.bigx.web.common.service;

import com.cqcnihao.bigx.common.auth.AuthStpInterface;
import com.cqcnihao.bigx.web.common.mapper.AuthMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.List;

@Component
@RequiredArgsConstructor
public class SaTokenPermissionLoader implements AuthStpInterface {

    private final AuthMapper authMapper;

    @Override
    public List<String> loadRoles(Long userId) {
        if (userId == null) return Collections.emptyList();
        List<String> roles = authMapper.selectRoleCodesByUserId(userId);
        return roles != null ? roles : Collections.emptyList();
    }

    @Override
    public List<String> loadPermissions(Long userId) {
        if (userId == null) return Collections.emptyList();
        List<String> perms = authMapper.selectPermissionCodesByUserId(userId);
        return perms != null ? perms : Collections.emptyList();
    }
}