package com.finlab.common;

import java.time.Instant;

/** 所有业务实体基类：多租户 + 审计 + 乐观锁 + 软删除（见 CLAUDE.md 第 8 节红线）。 */
public abstract class BaseEntity {
    private Long id;
    private Long tenantId;        // 语义=学校/机构
    private String createdBy;
    private Instant createdAt;
    private String updatedBy;
    private Instant updatedAt;
    private Instant deletedAt;    // 软删除
    private Long version;         // 乐观锁

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getTenantId() { return tenantId; }
    public void setTenantId(Long tenantId) { this.tenantId = tenantId; }
    public Long getVersion() { return version; }
    public void setVersion(Long version) { this.version = version; }
    public Instant getDeletedAt() { return deletedAt; }
    public void setDeletedAt(Instant deletedAt) { this.deletedAt = deletedAt; }
}
