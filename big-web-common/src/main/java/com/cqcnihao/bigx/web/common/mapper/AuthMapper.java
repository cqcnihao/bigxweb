package com.cqcnihao.bigx.web.common.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;
import com.cqcnihao.bigx.web.common.datasource.DS;

import java.util.List;

@DS("auth")
@Mapper
public interface AuthMapper {

    /**
     * 用户角色 = 直绑角色(sys_user_role) + 部门绑定角色(sys_dept_role，经用户所属部门继承)
     * 与 big-auth SysUserMapper.selectAllRoleCodesByUserId 语义对齐
     */
    @Select("SELECT DISTINCT r.role_code FROM sys_role r " +
            "INNER JOIN sys_user_role ur ON r.role_code = ur.role_code " +
            "WHERE ur.user_id = #{userId} AND r.status = 1 " +
            "UNION " +
            "SELECT DISTINCT r.role_code FROM sys_role r " +
            "INNER JOIN sys_dept_role dr ON r.role_code = dr.role_code " +
            "INNER JOIN sys_user u ON dr.dept_id = u.dept_id " +
            "WHERE u.id = #{userId} AND r.status = 1")
    List<String> selectRoleCodesByUserId(Long userId);

    /**
     * 用户权限 = 直绑角色 + 部门绑定角色 所挂权限码的并集
     */
    @Select("SELECT DISTINCT p.perm_code FROM sys_permission p " +
            "INNER JOIN sys_role_permission rp ON p.perm_code = rp.perm_code " +
            "WHERE p.status = 1 AND rp.role_code IN (" +
            "  SELECT ur.role_code FROM sys_user_role ur WHERE ur.user_id = #{userId}" +
            "  UNION" +
            "  SELECT dr.role_code FROM sys_dept_role dr INNER JOIN sys_user u ON dr.dept_id = u.dept_id WHERE u.id = #{userId}" +
            ")")
    List<String> selectPermissionCodesByUserId(Long userId);
}