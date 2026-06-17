package com.finlab.audit;

import java.time.LocalDateTime;

/** 操作审计日志读视图（管理端查询返回）。 */
public record AuditLogView(
        Long id,
        LocalDateTime createdAt,
        String username,
        String role,
        String action,
        String target,
        String result,
        String ip) {

    static AuditLogView of(AuditLogPO po) {
        return new AuditLogView(po.getId(), po.getCreatedAt(), po.getUsername(), po.getRole(),
                po.getAction(), po.getTarget(), po.getResult(), po.getIp());
    }
}
