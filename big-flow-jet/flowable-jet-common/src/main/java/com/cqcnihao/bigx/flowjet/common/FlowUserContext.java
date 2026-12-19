package com.cqcnihao.bigx.flowjet.common;

/** 当前请求的操作人上下文，由鉴权过滤器写入并在 finally 清理。 */
public final class FlowUserContext {

    private static final ThreadLocal<FlowUser> HOLDER = new ThreadLocal<>();

    private FlowUserContext() {}

    public static void set(FlowUser user) { HOLDER.set(user); }
    public static FlowUser get() { return HOLDER.get(); }
    public static void clear() { HOLDER.remove(); }
}
