package com.cqcnihao.bigx.quartz.config;

import com.cqcnihao.bigx.common.auth.AuthStpInterface;
import com.cqcnihao.bigx.quartz.mapper.QuartzAuthMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.List;

@Component
@RequiredArgsConstructor
public class QuartzStpInterfaceImpl implements AuthStpInterface {

    private final QuartzAuthMapper authMapper;

    @Override
    public List<String> loadRoles(Long userId) {
        List<String> roles = authMapper.selectRoleCodesByUserId(userId);
        return roles != null ? roles : Collections.emptyList();
    }

    @Override
    public List<String> loadPermissions(Long userId) {
        List<String> perms = authMapper.selectPermissionCodesByUserId(userId);
        return perms != null ? perms : Collections.emptyList();
    }
}