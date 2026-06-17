package com.finlab.audit;

import com.finlab.common.CurrentContext;
import com.finlab.iam.AuthenticatedUser;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.lang.NonNull;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.time.LocalDateTime;
import java.util.Set;

/**
 * 操作审计拦截器：在 {@code afterCompletion} 把写操作（POST/PUT/DELETE /api/**）落 audit_log。
 *
 * <p>无侵入——不改各业务 service。拦截器在 DispatcherServlet 内执行，此时 {@link CurrentContext}
 * 与 SecurityContext 仍在（JwtAuthFilter 的 finally clear 发生在过滤链返回之后）。
 * 写库失败只记日志不抛，绝不影响主请求（审计是旁路）。
 *
 * <p>注：被安全过滤链直接拒绝的 403（如学生 POST 教师专属端点）不进 DispatcherServlet，
 * 拦截器不触发；业务级驳回（不相容职务分离等 service 抛 BusinessException→400）会被记为 DENY。
 */
@Component
public class AuditInterceptor implements HandlerInterceptor {

    private static final Logger log = LoggerFactory.getLogger(AuditInterceptor.class);
    private static final Set<String> AUDITED_METHODS = Set.of("POST", "PUT", "DELETE");

    private final AuditLogMapper mapper;

    public AuditInterceptor(AuditLogMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public void afterCompletion(@NonNull HttpServletRequest req, @NonNull HttpServletResponse res,
                                @NonNull Object handler, Exception ex) {
        try {
            String method = req.getMethod();
            String path = req.getRequestURI();
            if (!AUDITED_METHODS.contains(method)) return;          // 只记写操作，GET 降噪
            if (path == null || !path.startsWith("/api/")) return;  // 只记 /api/**
            if (path.startsWith("/api/auth/")) return;              // 登录单独处理，MVP 跳过

            AuditLogPO po = new AuditLogPO();
            po.setTenantId(CurrentContext.tenantId());
            po.setUserId(CurrentContext.userId());
            fillPrincipal(po);
            po.setAction(AuditActions.label(method, path));
            po.setMethod(method);
            po.setPath(path);
            po.setTarget(path);
            po.setResult(classify(res.getStatus()));
            po.setIp(clientIp(req));
            po.setCreatedAt(LocalDateTime.now());
            mapper.insert(po);
        } catch (Exception loggingError) {
            // 审计旁路：任何异常都不得影响主请求
            log.warn("写操作审计日志失败（已忽略，不影响业务）: {} {}", req.getMethod(), req.getRequestURI(), loggingError);
        }
    }

    /** 优先取认证 principal 的登录账号/角色；取不到再回退 CurrentContext 的角色。 */
    private void fillPrincipal(AuditLogPO po) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof AuthenticatedUser u) {
            po.setUsername(u.username());
            po.setRole(u.role().name());
            return;
        }
        CurrentContext.Ctx ctx = CurrentContext.get();
        if (ctx != null) po.setRole(ctx.role());
    }

    /** 2xx=OK / 5xx=FAIL / 其余(4xx 含 400 业务驳回、403 越权)=DENY。 */
    private static String classify(int status) {
        if (status >= 200 && status < 300) return "OK";
        if (status >= 500) return "FAIL";
        return "DENY";
    }

    /** X-Forwarded-For 首段优先，否则 remoteAddr。 */
    private static String clientIp(HttpServletRequest req) {
        String xff = req.getHeader("X-Forwarded-For");
        if (xff != null && !xff.isBlank()) return xff.split(",")[0].trim();
        return req.getRemoteAddr();
    }
}
