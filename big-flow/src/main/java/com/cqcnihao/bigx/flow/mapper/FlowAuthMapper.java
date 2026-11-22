package com.cqcnihao.bigx.flow.mapper;

import com.cqcnihao.bigx.web.common.datasource.DS;
import com.cqcnihao.bigx.web.common.mapper.AuthMapper;
import org.apache.ibatis.annotations.Mapper;
import org.springframework.context.annotation.Primary;

@Mapper
@DS("auth")
@Primary
public interface FlowAuthMapper extends AuthMapper {
}