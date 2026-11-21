package com.cqcnihao.bigx.auth.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cqcnihao.bigx.auth.entity.SysMenu;
import org.apache.ibatis.annotations.Mapper;

/** 系统菜单表 Mapper（通用 CRUD 由 MyBatis-Plus 提供） */
@Mapper
public interface SysMenuMapper extends BaseMapper<SysMenu> {
}