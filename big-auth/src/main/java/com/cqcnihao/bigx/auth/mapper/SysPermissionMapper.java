package com.cqcnihao.bigx.auth.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cqcnihao.bigx.auth.entity.SysPermission;
import org.apache.ibatis.annotations.Mapper;

/** 系统权限表 Mapper（通用 CRUD 由 MyBatis-Plus 提供） */
@Mapper
public interface SysPermissionMapper extends BaseMapper<SysPermission> {
}
