package com.finlab.analysis.infra;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 财务分析题持久化对象（给定报表数据，引擎据此算标准比率）。 */
@TableName("analysis_task")
public class AnalysisTaskPO {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long tenantId;
    private Long accountSetId;
    private String period;
    private String title;
    private String mode;
    // 资产负债表项
    private BigDecimal currentAssets;
    private BigDecimal inventory;
    private BigDecimal accountsReceivable;
    private BigDecimal totalAssets;
    private BigDecimal currentLiabilities;
    private BigDecimal totalLiabilities;
    private BigDecimal ownerEquity;
    // 利润表项
    private BigDecimal revenue;
    private BigDecimal operatingCost;
    private BigDecimal netProfit;
    // 发展能力对比项（S8a-2）：上期/期初
    private BigDecimal priorRevenue;
    private BigDecimal priorNetProfit;
    private BigDecimal priorTotalAssets;
    private BigDecimal priorOwnerEquity;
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
    public BigDecimal getCurrentAssets() { return currentAssets; }
    public void setCurrentAssets(BigDecimal currentAssets) { this.currentAssets = currentAssets; }
    public BigDecimal getInventory() { return inventory; }
    public void setInventory(BigDecimal inventory) { this.inventory = inventory; }
    public BigDecimal getAccountsReceivable() { return accountsReceivable; }
    public void setAccountsReceivable(BigDecimal accountsReceivable) { this.accountsReceivable = accountsReceivable; }
    public BigDecimal getTotalAssets() { return totalAssets; }
    public void setTotalAssets(BigDecimal totalAssets) { this.totalAssets = totalAssets; }
    public BigDecimal getCurrentLiabilities() { return currentLiabilities; }
    public void setCurrentLiabilities(BigDecimal currentLiabilities) { this.currentLiabilities = currentLiabilities; }
    public BigDecimal getTotalLiabilities() { return totalLiabilities; }
    public void setTotalLiabilities(BigDecimal totalLiabilities) { this.totalLiabilities = totalLiabilities; }
    public BigDecimal getOwnerEquity() { return ownerEquity; }
    public void setOwnerEquity(BigDecimal ownerEquity) { this.ownerEquity = ownerEquity; }
    public BigDecimal getRevenue() { return revenue; }
    public void setRevenue(BigDecimal revenue) { this.revenue = revenue; }
    public BigDecimal getOperatingCost() { return operatingCost; }
    public void setOperatingCost(BigDecimal operatingCost) { this.operatingCost = operatingCost; }
    public BigDecimal getNetProfit() { return netProfit; }
    public void setNetProfit(BigDecimal netProfit) { this.netProfit = netProfit; }
    public BigDecimal getPriorRevenue() { return priorRevenue; }
    public void setPriorRevenue(BigDecimal priorRevenue) { this.priorRevenue = priorRevenue; }
    public BigDecimal getPriorNetProfit() { return priorNetProfit; }
    public void setPriorNetProfit(BigDecimal priorNetProfit) { this.priorNetProfit = priorNetProfit; }
    public BigDecimal getPriorTotalAssets() { return priorTotalAssets; }
    public void setPriorTotalAssets(BigDecimal priorTotalAssets) { this.priorTotalAssets = priorTotalAssets; }
    public BigDecimal getPriorOwnerEquity() { return priorOwnerEquity; }
    public void setPriorOwnerEquity(BigDecimal priorOwnerEquity) { this.priorOwnerEquity = priorOwnerEquity; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
