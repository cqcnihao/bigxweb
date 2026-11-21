package com.cqcnihao.bigx.auth.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cqcnihao.bigx.auth.entity.SysUserRole;
import org.apache.ibatis.annotations.Mapper;

/** 用户-角色关联表 Mapper（真实库按 role_code 关联，无 role_id 列） */
@Mapper
public interface SysUserRoleMapper extends BaseMapper<SysUserRole> {
}
