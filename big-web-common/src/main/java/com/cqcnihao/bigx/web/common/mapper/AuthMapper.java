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

    /** 用户所属部门 id（未归属部门返回 null） */
    @Select("SELECT u.dept_id FROM sys_user u WHERE u.id = #{userId}")
    Long selectUserDeptId(Long userId);

    /**
     * 用户数据权限（角色维度，含部门绑定角色）：MIN(sys_role.data_scope)
     * 1-全部 2-本部门及以下 3-仅本部门 4-仅本人
     */
    @Select("SELECT MIN(r.data_scope) FROM sys_role r WHERE r.status = 1 AND r.role_code IN (" +
            "  SELECT ur.role_code FROM sys_user_role ur WHERE ur.user_id = #{userId}" +
            "  UNION" +
            "  SELECT dr.role_code FROM sys_dept_role dr INNER JOIN sys_user u ON dr.dept_id = u.dept_id WHERE u.id = #{userId}" +
            ")")
    Integer selectMinDataScopeByAllRoles(Long userId);

    /** 用户所属部门的数据权限(sys_dept.data_scope):1-全部 2-本部门 3-仅本人 */
    @Select("SELECT d.data_scope FROM sys_dept d " +
            "INNER JOIN sys_user u ON u.dept_id = d.id " +
            "WHERE u.id = #{userId} AND d.status = 1")
    Integer selectDeptDataScopeByUserId(Long userId);
}