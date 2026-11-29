package com.cqcnihao.bigx.common.datascope;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cqcnihao.bigx.common.annotation.DataScope;
import com.cqcnihao.bigx.common.annotation.DataScopeType;

/**
 * 业务数据权限公共基接口。
 * 需要数据权限的业务 Mapper 继承本接口即可，无需重复声明 @DataScope 注解。
 * 默认策略：按部门(dept_id)过滤；SELF 场景按创建人(create_by)过滤。
 * 拦截器沿接口层级递归查找注解（见 DataScopeHelper.findDataScopeAnnotation）。
 */
@DataScope(value = DataScopeType.DEPT_ID, column = "dept_id", selfColumn = "create_by")
public interface DataScopeMapper<T> extends BaseMapper<T> {
}
