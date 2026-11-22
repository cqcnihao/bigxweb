package com.cqcnihao.bigx.flow.health;

import lombok.extern.slf4j.Slf4j;
import org.flowable.engine.RepositoryService;
import org.flowable.engine.RuntimeService;
import org.flowable.engine.repository.ProcessDefinition;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Flowable 引擎健康检查
 * <p>
 * 注册到 Spring Boot Actuator，通过 /actuator/health 暴露引擎状态。
 *
 * @author bigweb
 */
@Slf4j
@Component("flowableEngine")
public class FlowableHealthIndicator implements HealthIndicator {

    @Autowired
    private RepositoryService repositoryService;

    @Autowired
    private RuntimeService runtimeService;

    @Override
    public Health health() {
        try {
            // 通过查询引擎基本信息检查引擎是否运行中
            long processDefinitionCount = repositoryService.createProcessDefinitionQuery().count();

            // 统计运行中的流程实例
            long runningInstances = runtimeService.createProcessInstanceQuery().count();

            // 统计挂起的流程定义
            long suspendedDefinitions = repositoryService.createProcessDefinitionQuery()
                    .suspended().count();

            // 统计已部署的流程定义
            List<ProcessDefinition> latestDefinitions = repositoryService
                    .createProcessDefinitionQuery()
                    .latestVersion()
                    .list();

            return Health.up()
                    .withDetail("engine", "Flowable")
                    .withDetail("processDefinitions", processDefinitionCount)
                    .withDetail("runningInstances", runningInstances)
                    .withDetail("suspendedDefinitions", suspendedDefinitions)
                    .withDetail("latestVersions", latestDefinitions.size())
                    .build();

        } catch (Exception e) {
            log.error("Flowable引擎健康检查失败", e);
            return Health.down()
                    .withDetail("error", e.getMessage())
                    .build();
        }
    }
}
