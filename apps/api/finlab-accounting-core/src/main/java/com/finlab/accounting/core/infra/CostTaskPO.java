package com.finlab.accounting.core.infra;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 成本核算题（品种法）持久化对象。 */
@TableName("cost_task")
public class CostTaskPO {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long tenantId;
    private Long accountSetId;
    private String period;
    private String title;
    private String method;
    private String mode;
    private String allocationBasis;
    private String wipMethod;
    private BigDecimal totalOverhead;
    private String status;
    private Long carryVoucherId;
    private String carryIdempotencyKey;
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getTenantId() { return tenantId; }
    public void setTenantId(Long tenantId) { this.tenantId = tenantId; }
    public Long getAccountSetId() { return accountSetId; }
    public void setAccountSetId(Long accountSetId) { this.accountSetId = accountSetId; }
    public String getPeriod() { return period; }
    public void setPeriod(String period) { this.period = period; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getMethod() { return method; }
    public void setMethod(String method) { this.method = method; }
    public String getMode() { return mode; }
    public void setMode(String mode) { this.mode = mode; }
    public String getAllocationBasis() { return allocationBasis; }
    public void setAllocationBasis(String allocationBasis) { this.allocationBasis = allocationBasis; }
    public String getWipMethod() { return wipMethod; }
    public void setWipMethod(String wipMethod) { this.wipMethod = wipMethod; }
    public BigDecimal getTotalOverhead() { return totalOverhead; }
    public void setTotalOverhead(BigDecimal totalOverhead) { this.totalOverhead = totalOverhead; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Long getCarryVoucherId() { return carryVoucherId; }
    public void setCarryVoucherId(Long carryVoucherId) { this.carryVoucherId = carryVoucherId; }
    public String getCarryIdempotencyKey() { return carryIdempotencyKey; }
    public void setCarryIdempotencyKey(String carryIdempotencyKey) { this.carryIdempotencyKey = carryIdempotencyKey; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
