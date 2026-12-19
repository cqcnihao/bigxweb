package com.cqcnihao.bigx.flowjet.core.spi;

import com.cqcnihao.bigx.flowjet.common.FlowUser;

import java.util.List;

/** 用户搜索 SPI，供 /flow_jet/group/search_user 使用。 */
public interface UserFindProvider {
    List<FlowUser> search(String keyword);
}
