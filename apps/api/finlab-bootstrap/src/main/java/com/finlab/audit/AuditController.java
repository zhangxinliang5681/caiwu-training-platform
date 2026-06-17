package com.finlab.audit;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.finlab.common.CurrentContext;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 管理端操作审计日志查询。整段仅 ROLE_ADMIN（见 SecurityConfig /api/admin/**）。
 * MVP 返回当前租户最近 N 条（默认 200），支持按角色/结果/关键词过滤，created_at 倒序。
 */
@RestController
@RequestMapping("/api/admin/audit-logs")
public class AuditController {

    private static final int MAX_LIMIT = 500;

    private final AuditLogMapper mapper;

    public AuditController(AuditLogMapper mapper) {
        this.mapper = mapper;
    }

    @GetMapping
    public List<AuditLogView> list(
            @RequestParam(required = false) String role,
            @RequestParam(required = false) String result,
            @RequestParam(required = false) String kw,
            @RequestParam(defaultValue = "200") int limit) {

        int cappedLimit = Math.max(1, Math.min(limit, MAX_LIMIT));
        QueryWrapper<AuditLogPO> q = new QueryWrapper<>();
        q.eq("tenant_id", CurrentContext.tenantId());
        if (role != null && !role.isBlank()) q.eq("role", role);
        if (result != null && !result.isBlank()) q.eq("result", result);
        if (kw != null && !kw.isBlank()) {
            q.and(w -> w.like("username", kw).or().like("action", kw).or().like("target", kw));
        }
        q.orderByDesc("created_at").last("limit " + cappedLimit);
        return mapper.selectList(q).stream().map(AuditLogView::of).toList();
    }
}
