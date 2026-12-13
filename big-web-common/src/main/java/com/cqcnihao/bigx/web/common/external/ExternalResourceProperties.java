package com.cqcnihao.bigx.web.common.external;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 外来资源白名单配置。
 * <p>
 * 第三方资源（如 db-scheduler-ui）的放行规则登记在 {@code sys_external_resource} 表，
 * 由 {@link ExternalResourceRegistry} 读取并注入 sa-token 拦截器。
 * <p>
 * 不提供兜底配置：读不到规则（表内无本服务记录、或 DB 异常且无历史快照）时
 * <b>不放行任何外来资源</b>（fail-closed），避免"库一挂就放行"。
 */
@ConfigurationProperties(prefix = "big.external-resource")
public class ExternalResourceProperties {

    /** 开关：关闭后不装配注册表，外来资源按普通接口处理（仅要求登录）。 */
    private boolean enabled = true;

    /** 刷新间隔（秒），<=0 表示只在启动时加载一次。 */
    private int refreshSeconds = 30;

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public int getRefreshSeconds() {
        return refreshSeconds;
    }

    public void setRefreshSeconds(int refreshSeconds) {
        this.refreshSeconds = refreshSeconds;
    }
}
