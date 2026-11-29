package com.cqcnihao.bigx.auth.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cqcnihao.bigx.auth.entity.SysDept;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface SysDeptMapper extends BaseMapper<SysDept> {

    @Select("WITH RECURSIVE dept_tree AS (" +
            "  SELECT id FROM sys_dept WHERE id = #{deptId}" +
            "  UNION ALL" +
            "  SELECT d.id FROM sys_dept d INNER JOIN dept_tree t ON d.parent_id = t.id" +
            ") SELECT id FROM dept_tree")
    List<Long> selectAllChildrenIds(@Param("deptId") Long deptId);
}