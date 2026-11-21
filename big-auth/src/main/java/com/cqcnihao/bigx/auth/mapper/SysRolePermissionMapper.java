package com.cqcnihao.bigx.auth.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cqcnihao.bigx.auth.entity.SysRolePermission;
import org.apache.ibatis.annotations.Mapper;

/** 角色-权限关联表 Mapper */
@Mapper
public interface SysRolePermissionMapper extends BaseMapper<SysRolePermission> {
}
