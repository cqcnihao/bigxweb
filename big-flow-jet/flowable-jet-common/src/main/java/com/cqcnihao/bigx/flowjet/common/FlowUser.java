package com.cqcnihao.bigx.flowjet.common;

/** 当前操作人；接入方通过 Supplier&lt;FlowUser&gt; Bean 或 X-User-* 头提供。 */
public class FlowUser {

    private Long id;
    /** 非数字用户 ID（如 UUID/账号名）时使用；idAsString() 优先返回 userId。 */
    private String userId;
    private String username;
    private String realName;
    private String tenantId;
    private String email;

    public static Builder builder() { return new Builder(); }

    public Long getId() { return id; }
    public String getUserId() { return userId; }
    public String getUsername() { return username; }
    public String getRealName() { return realName; }
    public String getTenantId() { return tenantId; }
    public String getEmail() { return email; }
    public String idAsString() {
        if (userId != null && !userId.isBlank()) {
            return userId;
        }
        return id == null ? null : String.valueOf(id);
    }

    public static final class Builder {
        private final FlowUser user = new FlowUser();

        public Builder id(Long id) { user.id = id; return this; }
        public Builder userId(String userId) { user.userId = userId; return this; }
        public Builder username(String username) { user.username = username; return this; }
        public Builder realName(String realName) { user.realName = realName; return this; }
        public Builder tenantId(String tenantId) { user.tenantId = tenantId; return this; }
        public Builder email(String email) { user.email = email; return this; }
        public FlowUser build() { return user; }
    }
}
