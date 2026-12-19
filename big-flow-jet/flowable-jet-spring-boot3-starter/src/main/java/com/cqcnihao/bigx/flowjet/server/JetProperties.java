package com.cqcnihao.bigx.flowjet.server;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Flowable Jet 服务端配置；三个鉴权能力可独立开关。 */
@ConfigurationProperties(prefix = "flowable-jet")
public class JetProperties {

    private boolean enabled = true;
    /** 请求头身份透传：X-User-Id / X-User-Name / X-User-Roles / X-User-Permissions */
    private boolean identityHeaderEnabled = true;
    /** 数据权限：流程只对关系人（发起人/办理人/候选/指定角色）可见 */
    private boolean dataScopeEnabled = true;
    /**
     * 多租户：查询按 tenant_id = ? OR tenant_id IS NULL 过滤（存量 NULL 行不迁移）。
     * 默认关闭，需显式开启；开启后登录用户缺 X-Tenant-Id 头会 401（签名调用除外）。
     */
    private boolean tenantEnabled = false;
    private String tenantIdHeader = "X-Tenant-Id";
    /** 服务间 HMAC-SHA256 签名 */
    private boolean hmacEnabled = false;
    private String hmacSecret = "";
    private String signatureHeader = "X-Jet-Sign";
    private String timestampHeader = "X-Jet-Timestamp";

    /** 六段式服务间签名（对齐上游）：X-App-Id + X-Timestamp + X-Nonce + X-Sign */
    private boolean signEnabled = false;
    private java.util.Map<String, String> signApps = new java.util.LinkedHashMap<>();
    private long signTimeWindow = 5 * 60 * 1000L;
    private int signNonceMaxSize = 100000;

    /** 事件投递目标：客户端 starter 的接收地址 */
    private String clientBaseUrl = "";
    private String clientEventPath = "/flow-jet/client/events";
    /** 投递失败退避：maxAttempts 次后进死信 */
    private int maxAttempts = 5;
    private long retryBaseMillis = 1000;
    private long retryMaxMillis = 60000;
    private int dispatchBatchSize = 50;
    private long dispatchIntervalMillis = 1000;

    /** kafka | default（进程内事件）；与上游 flow-jet 对齐 */
    private String eventType = "default";
    private String topic = "flow_jet_msg";
    private long retryInterval = 30;
    private int retryBatchSize = 100;
    private int maxRetry = 3;
    private boolean webEnabled = true;
    /** 催办频控（分钟），同一流程间隔内只允许催一次；0=不限制 */
    private int urgeInterval = 5;

    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }

    public boolean isIdentityHeaderEnabled() { return identityHeaderEnabled; }
    public void setIdentityHeaderEnabled(boolean identityHeaderEnabled) { this.identityHeaderEnabled = identityHeaderEnabled; }

    public boolean isDataScopeEnabled() { return dataScopeEnabled; }
    public void setDataScopeEnabled(boolean dataScopeEnabled) { this.dataScopeEnabled = dataScopeEnabled; }

    public boolean isTenantEnabled() { return tenantEnabled; }
    public void setTenantEnabled(boolean tenantEnabled) { this.tenantEnabled = tenantEnabled; }

    public String getTenantIdHeader() { return tenantIdHeader; }
    public void setTenantIdHeader(String tenantIdHeader) { this.tenantIdHeader = tenantIdHeader; }

    public boolean isSignEnabled() { return signEnabled; }
    public void setSignEnabled(boolean signEnabled) { this.signEnabled = signEnabled; }

    public java.util.Map<String, String> getSignApps() { return signApps; }
    public void setSignApps(java.util.Map<String, String> signApps) { this.signApps = signApps; }

    public long getSignTimeWindow() { return signTimeWindow; }
    public void setSignTimeWindow(long signTimeWindow) { this.signTimeWindow = signTimeWindow; }

    public int getSignNonceMaxSize() { return signNonceMaxSize; }
    public void setSignNonceMaxSize(int signNonceMaxSize) { this.signNonceMaxSize = signNonceMaxSize; }

    public boolean isHmacEnabled() { return hmacEnabled; }
    public void setHmacEnabled(boolean hmacEnabled) { this.hmacEnabled = hmacEnabled; }

    public String getHmacSecret() { return hmacSecret; }
    public void setHmacSecret(String hmacSecret) { this.hmacSecret = hmacSecret; }

    public String getSignatureHeader() { return signatureHeader; }
    public void setSignatureHeader(String signatureHeader) { this.signatureHeader = signatureHeader; }

    public String getTimestampHeader() { return timestampHeader; }
    public void setTimestampHeader(String timestampHeader) { this.timestampHeader = timestampHeader; }

    public String getClientBaseUrl() { return clientBaseUrl; }
    public void setClientBaseUrl(String clientBaseUrl) { this.clientBaseUrl = clientBaseUrl; }

    public String getClientEventPath() { return clientEventPath; }
    public void setClientEventPath(String clientEventPath) { this.clientEventPath = clientEventPath; }

    public int getMaxAttempts() { return maxAttempts; }
    public void setMaxAttempts(int maxAttempts) { this.maxAttempts = maxAttempts; }

    public long getRetryBaseMillis() { return retryBaseMillis; }
    public void setRetryBaseMillis(long retryBaseMillis) { this.retryBaseMillis = retryBaseMillis; }

    public long getRetryMaxMillis() { return retryMaxMillis; }
    public void setRetryMaxMillis(long retryMaxMillis) { this.retryMaxMillis = retryMaxMillis; }

    public int getDispatchBatchSize() { return dispatchBatchSize; }
    public void setDispatchBatchSize(int dispatchBatchSize) { this.dispatchBatchSize = dispatchBatchSize; }

    public long getDispatchIntervalMillis() { return dispatchIntervalMillis; }
    public void setDispatchIntervalMillis(long dispatchIntervalMillis) { this.dispatchIntervalMillis = dispatchIntervalMillis; }

    public String getEventType() { return eventType; }
    public void setEventType(String eventType) {
        // 未知值退化为 default，避免三个条件 Bean 全部不装配导致启动失败
        if (eventType == null || !(eventType.equals("default") || eventType.equals("kafka") || eventType.equals("feign"))) {
            this.eventType = "default";
        } else {
            this.eventType = eventType;
        }
    }
    public String getTopic() { return topic; }
    public void setTopic(String topic) { this.topic = topic; }
    public long getRetryInterval() { return retryInterval; }
    public void setRetryInterval(long retryInterval) { this.retryInterval = retryInterval; }
    public int getRetryBatchSize() { return retryBatchSize; }
    public void setRetryBatchSize(int retryBatchSize) { this.retryBatchSize = retryBatchSize; }
    public int getMaxRetry() { return maxRetry; }
    public void setMaxRetry(int maxRetry) { this.maxRetry = maxRetry; }
    public int getUrgeInterval() { return urgeInterval; }
    public void setUrgeInterval(int urgeInterval) { this.urgeInterval = Math.max(0, urgeInterval); }
    public boolean isWebEnabled() { return webEnabled; }
    public void setWebEnabled(boolean webEnabled) { this.webEnabled = webEnabled; }
}
