package com.finlab.tax.infra;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 个人所得税申报题持久化对象。 */
@TableName("iit_task")
public class IitTaskPO {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long tenantId;
    private Long accountSetId;
    private String period;
    private String title;
    private String mode;
    private BigDecimal grossSalary;
    private BigDecimal threshold;
    private BigDecimal specialDeduction;
    private BigDecimal specialAdditionalDeduction;
    private BigDecimal otherDeduction;
    private String status;
    private Long paymentVoucherId;
    private String paymentIdempotencyKey;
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
    public BigDecimal getGrossSalary() { return grossSalary; }
    public void setGrossSalary(BigDecimal grossSalary) { this.grossSalary = grossSalary; }
    public BigDecimal getThreshold() { return threshold; }
    public void setThreshold(BigDecimal threshold) { this.threshold = threshold; }
    public BigDecimal getSpecialDeduction() { return specialDeduction; }
    public void setSpecialDeduction(BigDecimal specialDeduction) { this.specialDeduction = specialDeduction; }
    public BigDecimal getSpecialAdditionalDeduction() { return specialAdditionalDeduction; }
    public void setSpecialAdditionalDeduction(BigDecimal v) { this.specialAdditionalDeduction = v; }
    public BigDecimal getOtherDeduction() { return otherDeduction; }
    public void setOtherDeduction(BigDecimal otherDeduction) { this.otherDeduction = otherDeduction; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Long getPaymentVoucherId() { return paymentVoucherId; }
    public void setPaymentVoucherId(Long paymentVoucherId) { this.paymentVoucherId = paymentVoucherId; }
    public String getPaymentIdempotencyKey() { return paymentIdempotencyKey; }
    public void setPaymentIdempotencyKey(String paymentIdempotencyKey) { this.paymentIdempotencyKey = paymentIdempotencyKey; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
