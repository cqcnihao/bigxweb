package com.cqcnihao.bigx.auth.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cqcnihao.bigx.auth.entity.SysUser;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface SysUserMapper extends BaseMapper<SysUser> {

    @Select("SELECT u.*, GROUP_CONCAT(DISTINCT r.role_code) AS role_codes " +
            "FROM sys_user u " +
            "LEFT JOIN sys_user_role ur ON u.id = ur.user_id " +
            "LEFT JOIN sys_role r ON ur.role_code = r.role_code AND r.status = 1 " +
            "WHERE u.username = #{username} " +
            "GROUP BY u.id")
    SysUser selectByUsernameWithRoles(@Param("username") String username);

    @Select("SELECT r.role_code FROM sys_role r " +
            "INNER JOIN sys_user_role ur ON r.role_code = ur.role_code " +
            "WHERE ur.user_id = #{userId} AND r.status = 1")
    List<String> selectRoleCodesByUserId(@Param("userId") Long userId);

    @Select("SELECT p.perm_code FROM sys_permission p " +
            "INNER JOIN sys_role_permission rp ON p.perm_code = rp.perm_code " +
            "INNER JOIN sys_user_role ur ON rp.role_code = ur.role_code " +
            "WHERE ur.user_id = #{userId} AND p.status = 1")
    List<String> selectPermissionCodesByUserId(@Param("userId") Long userId);

    @Select("SELECT MIN(r.data_scope) FROM sys_role r " +
            "INNER JOIN sys_user_role ur ON r.role_code = ur.role_code " +
            "WHERE ur.user_id = #{userId} AND r.status = 1")
    Integer selectMinDataScope(@Param("userId") Long userId);

    @Select("SELECT DISTINCT dr.role_code FROM sys_dept_role dr " +
            "INNER JOIN sys_user u ON dr.dept_id = u.dept_id " +
            "INNER JOIN sys_role r ON dr.role_code = r.role_code AND r.status = 1 " +
            "WHERE u.id = #{userId}")
    List<String> selectDeptRoleCodesByUserId(@Param("userId") Long userId);

    @Select("SELECT role_code FROM sys_role WHERE role_code IN (" +
            "  SELECT ur.role_code FROM sys_user_role ur WHERE ur.user_id = #{userId}" +
            "  UNION" +
            "  SELECT dr.role_code FROM sys_dept_role dr INNER JOIN sys_user u ON dr.dept_id = u.dept_id WHERE u.id = #{userId}" +
            ") AND status = 1")
    List<String> selectAllRoleCodesByUserId(@Param("userId") Long userId);

    @Select("SELECT DISTINCT p.perm_code FROM sys_permission p " +
            "INNER JOIN sys_role_permission rp ON p.perm_code = rp.perm_code " +
            "INNER JOIN sys_role r ON rp.role_code = r.role_code AND r.status = 1 " +
            "WHERE p.status = 1 AND rp.role_code IN (" +
            "  SELECT ur.role_code FROM sys_user_role ur WHERE ur.user_id = #{userId}" +
            "  UNION" +
            "  SELECT dr.role_code FROM sys_dept_role dr INNER JOIN sys_user u ON dr.dept_id = u.dept_id WHERE u.id = #{userId}" +
            ")")
    List<String> selectAllPermissionCodesByUserId(@Param("userId") Long userId);

    @Select("SELECT MIN(r.data_scope) FROM sys_role r WHERE r.status = 1 AND r.role_code IN (" +
            "  SELECT ur.role_code FROM sys_user_role ur WHERE ur.user_id = #{userId}" +
            "  UNION" +
            "  SELECT dr.role_code FROM sys_dept_role dr INNER JOIN sys_user u ON dr.dept_id = u.dept_id WHERE u.id = #{userId}" +
            ")")
    Integer selectMinDataScopeByAllRoles(@Param("userId") Long userId);

    /** 用户所属部门的数据权限:1-全部 2-本部门 3-仅本人（用户未归属部门时返回 null） */
    @Select("SELECT d.data_scope FROM sys_dept d " +
            "INNER JOIN sys_user u ON u.dept_id = d.id " +
            "WHERE u.id = #{userId} AND d.status = 1")
    Integer selectDeptDataScopeByUserId(@Param("userId") Long userId);
}