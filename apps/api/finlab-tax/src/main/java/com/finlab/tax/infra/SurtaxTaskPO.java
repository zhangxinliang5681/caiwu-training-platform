package com.finlab.tax.infra;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 附加税费申报题持久化对象。 */
@TableName("surtax_task")
public class SurtaxTaskPO {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long tenantId;
    private Long accountSetId;
    private String period;
    private String title;
    private String mode;
    private BigDecimal vatPaid;
    private BigDecimal urbanRate;
    private BigDecimal educationRate;
    private BigDecimal localEducationRate;
    private String status;
    private Long accrualVoucherId;
    private String accrualIdempotencyKey;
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
    public BigDecimal getVatPaid() { return vatPaid; }
    public void setVatPaid(BigDecimal vatPaid) { this.vatPaid = vatPaid; }
    public BigDecimal getUrbanRate() { return urbanRate; }
    public void setUrbanRate(BigDecimal urbanRate) { this.urbanRate = urbanRate; }
    public BigDecimal getEducationRate() { return educationRate; }
    public void setEducationRate(BigDecimal educationRate) { this.educationRate = educationRate; }
    public BigDecimal getLocalEducationRate() { return localEducationRate; }
    public void setLocalEducationRate(BigDecimal localEducationRate) { this.localEducationRate = localEducationRate; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Long getAccrualVoucherId() { return accrualVoucherId; }
    public void setAccrualVoucherId(Long accrualVoucherId) { this.accrualVoucherId = accrualVoucherId; }
    public String getAccrualIdempotencyKey() { return accrualIdempotencyKey; }
    public void setAccrualIdempotencyKey(String accrualIdempotencyKey) { this.accrualIdempotencyKey = accrualIdempotencyKey; }
    public Long getPaymentVoucherId() { return paymentVoucherId; }
    public void setPaymentVoucherId(Long paymentVoucherId) { this.paymentVoucherId = paymentVoucherId; }
    public String getPaymentIdempotencyKey() { return paymentIdempotencyKey; }
    public void setPaymentIdempotencyKey(String paymentIdempotencyKey) { this.paymentIdempotencyKey = paymentIdempotencyKey; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
