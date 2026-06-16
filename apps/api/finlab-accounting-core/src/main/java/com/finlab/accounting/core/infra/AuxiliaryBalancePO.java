package com.finlab.accounting.core.infra;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;

import java.math.BigDecimal;

/** 辅助核算余额（科目×辅助项）持久化对象。 */
@TableName("auxiliary_balance")
public class AuxiliaryBalancePO {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long tenantId;
    private Long accountSetId;
    private String period;
    private Long accountId;
    private Long auxItemId;
    private BigDecimal opening;
    private BigDecimal debitIncurred;
    private BigDecimal creditIncurred;
    private BigDecimal closing;
    @Version
    private Long version;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getTenantId() { return tenantId; }
    public void setTenantId(Long tenantId) { this.tenantId = tenantId; }
    public Long getAccountSetId() { return accountSetId; }
    public void setAccountSetId(Long accountSetId) { this.accountSetId = accountSetId; }
    public String getPeriod() { return period; }
    public void setPeriod(String period) { this.period = period; }
    public Long getAccountId() { return accountId; }
    public void setAccountId(Long accountId) { this.accountId = accountId; }
    public Long getAuxItemId() { return auxItemId; }
    public void setAuxItemId(Long auxItemId) { this.auxItemId = auxItemId; }
    public BigDecimal getOpening() { return opening; }
    public void setOpening(BigDecimal opening) { this.opening = opening; }
    public BigDecimal getDebitIncurred() { return debitIncurred; }
    public void setDebitIncurred(BigDecimal debitIncurred) { this.debitIncurred = debitIncurred; }
    public BigDecimal getCreditIncurred() { return creditIncurred; }
    public void setCreditIncurred(BigDecimal creditIncurred) { this.creditIncurred = creditIncurred; }
    public BigDecimal getClosing() { return closing; }
    public void setClosing(BigDecimal closing) { this.closing = closing; }
    public Long getVersion() { return version; }
    public void setVersion(Long version) { this.version = version; }
}
