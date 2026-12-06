package com.cqcnihao.bigx.auth.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cqcnihao.bigx.auth.entity.SysUserPost;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface SysUserPostMapper extends BaseMapper<SysUserPost> {

    /** 用户已分配岗位的 id 列表（code → id 映射回显，对齐角色回显惯例） */
    @Select("SELECT p.id FROM sys_post p INNER JOIN sys_user_post up ON p.post_code = up.post_code " +
            "WHERE up.user_id = #{userId} AND p.status = 1")
    List<Long> selectPostIdsByUserId(@Param("userId") Long userId);
}
