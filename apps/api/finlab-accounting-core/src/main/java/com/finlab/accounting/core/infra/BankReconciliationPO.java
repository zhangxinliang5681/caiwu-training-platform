package com.finlab.accounting.core.infra;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 银行存款余额调节表(对账结果)持久化对象。 */
@TableName("bank_reconciliation")
public class BankReconciliationPO {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long tenantId;
    private Long accountSetId;
    private String period;
    private Long statementId;
    private BigDecimal companyBalance;
    private BigDecimal bankBalance;
    private BigDecimal companyAdjusted;
    private BigDecimal bankAdjusted;
    private Boolean balanced;
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getTenantId() { return tenantId; }
    public void setTenantId(Long tenantId) { this.tenantId = tenantId; }
    public Long getAccountSetId() { return accountSetId; }
    public void setAccountSetId(Long accountSetId) { this.accountSetId = accountSetId; }
    public String getPeriod() { return period; }
    public void setPeriod(String period) { this.period = period; }
    public Long getStatementId() { return statementId; }
    public void setStatementId(Long statementId) { this.statementId = statementId; }
    public BigDecimal getCompanyBalance() { return companyBalance; }
    public void setCompanyBalance(BigDecimal companyBalance) { this.companyBalance = companyBalance; }
    public BigDecimal getBankBalance() { return bankBalance; }
    public void setBankBalance(BigDecimal bankBalance) { this.bankBalance = bankBalance; }
    public BigDecimal getCompanyAdjusted() { return companyAdjusted; }
    public void setCompanyAdjusted(BigDecimal companyAdjusted) { this.companyAdjusted = companyAdjusted; }
    public BigDecimal getBankAdjusted() { return bankAdjusted; }
    public void setBankAdjusted(BigDecimal bankAdjusted) { this.bankAdjusted = bankAdjusted; }
    public Boolean getBalanced() { return balanced; }
    public void setBalanced(Boolean balanced) { this.balanced = balanced; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
