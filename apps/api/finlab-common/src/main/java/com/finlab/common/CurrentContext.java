package com.finlab.common;

import java.util.List;

/**
 * 当前请求上下文（租户/用户/角色/岗位），按线程持有。横切设施，只进 finlab-common。
 *
 * <p>由 Web 层过滤器在认证后 {@link #set} 写入、请求结束 {@link #clear} 清除（防线程复用泄漏）。
 * 业务服务读取 {@link #tenantId()}（未设置时回退默认租户 1，便于服务层单测/集成测试直接调用）
 * 与 {@link #userId()}。控制器对"代某用户操作"的接口应以 {@link #requireUserId()} 取当前用户，
 * 避免由客户端任意传入他人 id（越权）。
 */
public final class CurrentContext {

    /** 当前用户上下文快照。 */
    public record Ctx(Long userId, Long tenantId, String role, List<String> posts) {}

    private static final Long DEFAULT_TENANT = 1L;
    private static final ThreadLocal<Ctx> HOLDER = new ThreadLocal<>();

    private CurrentContext() {}

    public static void set(Ctx ctx) { HOLDER.set(ctx); }
    public static void clear() { HOLDER.remove(); }
    public static Ctx get() { return HOLDER.get(); }

    /** 当前用户 id；未认证为 null。 */
    public static Long userId() {
        Ctx c = HOLDER.get();
        return c == null ? null : c.userId();
    }

    /** 当前租户 id；未设置回退默认租户 1。 */
    public static Long tenantId() {
        Ctx c = HOLDER.get();
        return c == null || c.tenantId() == null ? DEFAULT_TENANT : c.tenantId();
    }

    /** 取当前用户 id，未认证抛 AUTH_REQUIRED。 */
    public static Long requireUserId() {
        Long u = userId();
        if (u == null) throw new BusinessException("AUTH_REQUIRED", "未认证");
        return u;
    }
}
