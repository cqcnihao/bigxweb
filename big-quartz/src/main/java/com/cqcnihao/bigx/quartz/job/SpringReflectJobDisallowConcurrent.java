package com.cqcnihao.bigx.quartz.job;

import org.quartz.DisallowConcurrentExecution;
import org.springframework.stereotype.Component;

@Component
@DisallowConcurrentExecution
public class SpringReflectJobDisallowConcurrent extends SpringReflectJob {
}