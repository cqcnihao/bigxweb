package com.cqcnihao.bigx.quartz.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface QuartzAuthMapper {

    @Select("SELECT r.role_code FROM sys_role r " +
            "INNER JOIN sys_user_role ur ON r.role_code = ur.role_code " +
            "WHERE ur.user_id = #{userId} AND r.status = 1")
    List<String> selectRoleCodesByUserId(Long userId);

    @Select("SELECT p.perm_code FROM sys_permission p " +
            "INNER JOIN sys_role_permission rp ON p.perm_code = rp.perm_code " +
            "INNER JOIN sys_user_role ur ON rp.role_code = ur.role_code " +
            "WHERE ur.user_id = #{userId} AND p.status = 1")
    List<String> selectPermissionCodesByUserId(Long userId);
}