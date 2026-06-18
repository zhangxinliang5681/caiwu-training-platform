package com.finlab.accounting.core.infra;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 银行对账标准答案持久化对象（账套×期间唯一）。outstandingJson=标准未达账项 [{type,amount,weight}]。 */
@TableName("recon_standard")
public class ReconStandardPO {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long tenantId;
    private Long accountSetId;
    private String period;
    private Boolean expectBalanced;
    private BigDecimal expectedAdjusted;
    private Integer balanceWeight;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getTenantId() { return tenantId; }
    public void setTenantId(Long tenantId) { this.tenantId = tenantId; }
    public Long getAccountSetId() { return accountSetId; }
    public void setAccountSetId(Long accountSetId) { this.accountSetId = accountSetId; }
    public String getPeriod() { return period; }
    public void setPeriod(String period) { this.period = period; }
    public Boolean getExpectBalanced() { return expectBalanced; }
    public void setExpectBalanced(Boolean expectBalanced) { this.expectBalanced = expectBalanced; }
    public BigDecimal getExpectedAdjusted() { return expectedAdjusted; }
    public void setExpectedAdjusted(BigDecimal expectedAdjusted) { this.expectedAdjusted = expectedAdjusted; }
    public Integer getBalanceWeight() { return balanceWeight; }
    public void setBalanceWeight(Integer balanceWeight) { this.balanceWeight = balanceWeight; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
