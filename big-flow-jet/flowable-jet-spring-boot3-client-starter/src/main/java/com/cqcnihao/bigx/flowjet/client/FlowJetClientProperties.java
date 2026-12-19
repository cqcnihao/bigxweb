package com.cqcnihao.bigx.flowjet.client;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** 客户端 starter 配置；接入方只需实现一个 JetApprovalStatusHandler。 */
@ConfigurationProperties(prefix = "flowable-jet.client")
public class FlowJetClientProperties {

    private boolean enabled = true;
    private boolean hmacEnabled = false;
    private String hmacSecret = "";
    private String signatureHeader = "X-Jet-Sign";
    private String timestampHeader = "X-Jet-Timestamp";
    private String eventPath = "/flow-jet/client/events";
    private long maxTimestampSkewMillis = 5 * 60 * 1000;

    /** 事件投递通道：default=HTTP 回调；kafka=Kafka 消费（与上游一致） */
    private String eventType = "default";

    /** 服务间六段签名凭证（对齐上游）；app-key 为空时不注册签名拦截器（修正上游无条件注册的坑） */
    private String appKey = "";
    private String appSecret = "";
    private String topic = "flow_jet_msg";
    private String consumerGroup = "flowable-jet-client";
    private boolean eventDeadEnabled = false;
    private String eventDeadTopic = "flow_jet_msg_dlt";
    private String eventDeadGroup = "flowable-jet-client-dlt";

    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public boolean isHmacEnabled() { return hmacEnabled; }
    public void setHmacEnabled(boolean hmacEnabled) { this.hmacEnabled = hmacEnabled; }
    public String getHmacSecret() { return hmacSecret; }
    public void setHmacSecret(String hmacSecret) { this.hmacSecret = hmacSecret; }
    public String getSignatureHeader() { return signatureHeader; }
    public void setSignatureHeader(String signatureHeader) { this.signatureHeader = signatureHeader; }
    public String getTimestampHeader() { return timestampHeader; }
    public void setTimestampHeader(String timestampHeader) { this.timestampHeader = timestampHeader; }
    public String getEventPath() { return eventPath; }
    public void setEventPath(String eventPath) { this.eventPath = eventPath; }
    public long getMaxTimestampSkewMillis() { return maxTimestampSkewMillis; }
    public void setMaxTimestampSkewMillis(long maxTimestampSkewMillis) { this.maxTimestampSkewMillis = maxTimestampSkewMillis; }

    public String getEventType() { return eventType; }
    public void setEventType(String eventType) { this.eventType = eventType; }
    public String getAppKey() { return appKey; }
    public void setAppKey(String appKey) { this.appKey = appKey; }
    public String getAppSecret() { return appSecret; }
    public void setAppSecret(String appSecret) { this.appSecret = appSecret; }
    public String getTopic() { return topic; }
    public void setTopic(String topic) { this.topic = topic; }
    public String getConsumerGroup() { return consumerGroup; }
    public void setConsumerGroup(String consumerGroup) { this.consumerGroup = consumerGroup; }
    public boolean isEventDeadEnabled() { return eventDeadEnabled; }
    public void setEventDeadEnabled(boolean eventDeadEnabled) { this.eventDeadEnabled = eventDeadEnabled; }
    public String getEventDeadTopic() { return eventDeadTopic; }
    public void setEventDeadTopic(String eventDeadTopic) { this.eventDeadTopic = eventDeadTopic; }
    public String getEventDeadGroup() { return eventDeadGroup; }
    public void setEventDeadGroup(String eventDeadGroup) { this.eventDeadGroup = eventDeadGroup; }
}
