package com.cqcnihao.bigx.web.common.service;

import com.cqcnihao.bigx.common.auth.AuthStpInterface;
import com.cqcnihao.bigx.web.common.datasource.DynamicDataSourceContextHolder;
import com.cqcnihao.bigx.web.common.mapper.AuthMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class SaTokenPermissionLoader implements AuthStpInterface {

    private static final String AUTH_DS = "auth";

    private final AuthMapper authMapper;

    @Override
    public List<String> loadRoles(Long userId) {
        if (userId == null) return Collections.emptyList();
        DynamicDataSourceContextHolder.setDataSource(AUTH_DS);
        try {
            List<String> roles = authMapper.selectRoleCodesByUserId(userId);
            return roles != null ? roles : Collections.emptyList();
        } finally {
            DynamicDataSourceContextHolder.clearDataSource();
        }
    }

    @Override
    public List<String> loadPermissions(Long userId) {
        if (userId == null) return Collections.emptyList();
        DynamicDataSourceContextHolder.setDataSource(AUTH_DS);
        try {
            List<String> perms = authMapper.selectPermissionCodesByUserId(userId);
            return perms != null ? perms : Collections.emptyList();
        } finally {
            DynamicDataSourceContextHolder.clearDataSource();
        }
    }
}