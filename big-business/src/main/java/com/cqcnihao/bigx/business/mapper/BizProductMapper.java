package com.cqcnihao.bigx.business.mapper;

import com.cqcnihao.bigx.business.entity.BizProduct;
import com.cqcnihao.bigx.common.datascope.DataScopeMapper;
import org.apache.ibatis.annotations.Mapper;

/**
 * 产品 Mapper。
 * 数据权限：继承 DataScopeMapper（按部门 dept_id 过滤；SELF 场景按创建人 create_by 过滤）。
 */
@Mapper
public interface BizProductMapper extends DataScopeMapper<BizProduct> {
}
