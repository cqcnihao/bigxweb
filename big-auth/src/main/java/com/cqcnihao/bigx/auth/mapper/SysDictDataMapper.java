package com.cqcnihao.bigx.auth.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cqcnihao.bigx.auth.entity.SysDictData;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface SysDictDataMapper extends BaseMapper<SysDictData> {

    @Select("SELECT d.*, COALESCE(t.label, d.label) AS localized_label " +
            "FROM sys_dict_data d " +
            "LEFT JOIN sys_dict_data_lang t ON t.data_id = d.id AND t.lang_code = #{langCode} " +
            "WHERE d.dict_code = #{dictCode} AND d.status = 1 " +
            "ORDER BY d.sort")
    List<SysDictData> selectLocalized(@Param("dictCode") String dictCode,
                                       @Param("langCode") String langCode);
}