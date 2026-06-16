package com.finlab.teaching.infra;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.math.BigDecimal;

/** 案例标准答案模板行。 */
@TableName("case_standard_line")
public class CaseStandardLinePO {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long tenantId;
    private Long caseId;
    private String accountCode;
    private String accountName;
    private String direction;
    private BigDecimal expectedClosing;
    private Integer weight;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getTenantId() { return tenantId; }
    public void setTenantId(Long tenantId) { this.tenantId = tenantId; }
    public Long getCaseId() { return caseId; }
    public void setCaseId(Long caseId) { this.caseId = caseId; }
    public String getAccountCode() { return accountCode; }
    public void setAccountCode(String accountCode) { this.accountCode = accountCode; }
    public String getAccountName() { return accountName; }
    public void setAccountName(String accountName) { this.accountName = accountName; }
    public String getDirection() { return direction; }
    public void setDirection(String direction) { this.direction = direction; }
    public BigDecimal getExpectedClosing() { return expectedClosing; }
    public void setExpectedClosing(BigDecimal expectedClosing) { this.expectedClosing = expectedClosing; }
    public Integer getWeight() { return weight; }
    public void setWeight(Integer weight) { this.weight = weight; }
}
