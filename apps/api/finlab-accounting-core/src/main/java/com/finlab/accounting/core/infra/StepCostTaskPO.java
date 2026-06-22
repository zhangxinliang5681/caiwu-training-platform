package com.finlab.accounting.core.infra;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 分步法成本核算题持久化对象（S6f）。 */
@TableName("step_cost_task")
public class StepCostTaskPO {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long tenantId;
    private Long accountSetId;
    private String period;
    private String title;
    private String mode;
    private String status;
    private String method;                       // S6h: SEQUENTIAL（逐步结转）/ PARALLEL（平行结转）
    private BigDecimal finishedGoodsQuantity;     // S6h: 平行结转法产成品产量（逐步法为 null）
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
    public String getMode() { return mode; }
    public void setMode(String mode) { this.mode = mode; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getMethod() { return method; }
    public void setMethod(String method) { this.method = method; }
    public BigDecimal getFinishedGoodsQuantity() { return finishedGoodsQuantity; }
    public void setFinishedGoodsQuantity(BigDecimal v) { this.finishedGoodsQuantity = v; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
