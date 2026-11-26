package com.cqcnihao.bigx.web.common.datasource;

import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.datasource.lookup.AbstractRoutingDataSource;

@Slf4j
public class DynamicRoutingDataSource extends AbstractRoutingDataSource {

    @Override
    protected Object determineCurrentLookupKey() {
        String key = DynamicDataSourceContextHolder.getDataSource();
        log.debug("[DynamicRoutingDataSource] determineCurrentLookupKey() = '{}'", key);
        return key;
    }
}