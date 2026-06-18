package com.finlab.capstone;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

/** 分行业综合案例持久化对象（会计标准答案复用 teaching.training_case，由 teachingCaseId 引用）。 */
@TableName("capstone_case")
public class CapstoneCasePO {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long tenantId;
    private Long teachingCaseId;
    private String seedKey;
    private String title;
    private String industry;
    private String period;
    private String mode;
    private String businessDesc;
    private Integer accountingWeight;
    private Integer taxWeight;
    private Integer analysisWeight;
    private LocalDateTime createdAt;
    private LocalDateTime deletedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getTenantId() { return tenantId; }
    public void setTenantId(Long tenantId) { this.tenantId = tenantId; }
    public Long getTeachingCaseId() { return teachingCaseId; }
    public void setTeachingCaseId(Long teachingCaseId) { this.teachingCaseId = teachingCaseId; }
    public String getSeedKey() { return seedKey; }
    public void setSeedKey(String seedKey) { this.seedKey = seedKey; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getIndustry() { return industry; }
    public void setIndustry(String industry) { this.industry = industry; }
    public String getPeriod() { return period; }
    public void setPeriod(String period) { this.period = period; }
    public String getMode() { return mode; }
    public void setMode(String mode) { this.mode = mode; }
    public String getBusinessDesc() { return businessDesc; }
    public void setBusinessDesc(String businessDesc) { this.businessDesc = businessDesc; }
    public Integer getAccountingWeight() { return accountingWeight; }
    public void setAccountingWeight(Integer accountingWeight) { this.accountingWeight = accountingWeight; }
    public Integer getTaxWeight() { return taxWeight; }
    public void setTaxWeight(Integer taxWeight) { this.taxWeight = taxWeight; }
    public Integer getAnalysisWeight() { return analysisWeight; }
    public void setAnalysisWeight(Integer analysisWeight) { this.analysisWeight = analysisWeight; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getDeletedAt() { return deletedAt; }
    public void setDeletedAt(LocalDateTime deletedAt) { this.deletedAt = deletedAt; }
}
