package com.cqcnihao.bigx.flowjet.server.support;

/** 当前请求的身份上下文（由 JetIdentityFilter 写入，请求结束清理）。 */
public final class JetIdentity {

    private static final ThreadLocal<JetIdentity> HOLDER = new ThreadLocal<>();

    private final String userId;
    private final String userName;
    private final String roles;
    private final String permissions;

    public JetIdentity(String userId, String userName, String roles, String permissions) {
        this.userId = userId;
        this.userName = userName;
        this.roles = roles;
        this.permissions = permissions;
    }

    public static void set(JetIdentity identity) { HOLDER.set(identity); }
    public static void clear() { HOLDER.remove(); }
    public static JetIdentity current() { return HOLDER.get(); }

    public String userId() { return userId; }
    public String userName() { return userName; }

    public boolean hasRole(String role) {
        return contains(roles, role);
    }

    public boolean hasPermission(String permission) {
        return contains(permissions, permission);
    }

    private static boolean contains(String csv, String value) {
        if (csv == null || csv.isBlank() || value == null || value.isBlank()) {
            return false;
        }
        for (String item : csv.split(",")) {
            if (value.equals(item.trim())) {
                return true;
            }
        }
        return false;
    }
}
