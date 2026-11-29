package com.cqcnihao.bigx.auth.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cqcnihao.bigx.auth.entity.SysDeptRole;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface SysDeptRoleMapper extends BaseMapper<SysDeptRole> {

    @Select("SELECT DISTINCT dr.role_code, r.role_name, r.data_scope, r.status " +
            "FROM sys_dept_role dr " +
            "INNER JOIN sys_role r ON dr.role_code = r.role_code " +
            "WHERE dr.dept_id = #{deptId} " +
            "ORDER BY r.sort ASC")
    List<java.util.Map<String, Object>> selectRolesByDeptId(@Param("deptId") Long deptId);
}