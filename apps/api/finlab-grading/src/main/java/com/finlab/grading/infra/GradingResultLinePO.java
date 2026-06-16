package com.finlab.grading.infra;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.math.BigDecimal;

/** 判分明细持久化对象（逐科目结论，错误定位）。 */
@TableName("grading_result_line")
public class GradingResultLinePO {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long tenantId;
    private Long gradingResultId;
    private String accountCode;
    private String accountName;
    private String expectedDirection;
    private BigDecimal expectedClosing;
    private BigDecimal actualClosing;
    private String status;
    private Integer earnedPoints;
    private Integer weight;
    private String message;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getTenantId() { return tenantId; }
    public void setTenantId(Long tenantId) { this.tenantId = tenantId; }
    public Long getGradingResultId() { return gradingResultId; }
    public void setGradingResultId(Long gradingResultId) { this.gradingResultId = gradingResultId; }
    public String getAccountCode() { return accountCode; }
    public void setAccountCode(String accountCode) { this.accountCode = accountCode; }
    public String getAccountName() { return accountName; }
    public void setAccountName(String accountName) { this.accountName = accountName; }
    public String getExpectedDirection() { return expectedDirection; }
    public void setExpectedDirection(String expectedDirection) { this.expectedDirection = expectedDirection; }
    public BigDecimal getExpectedClosing() { return expectedClosing; }
    public void setExpectedClosing(BigDecimal expectedClosing) { this.expectedClosing = expectedClosing; }
    public BigDecimal getActualClosing() { return actualClosing; }
    public void setActualClosing(BigDecimal actualClosing) { this.actualClosing = actualClosing; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Integer getEarnedPoints() { return earnedPoints; }
    public void setEarnedPoints(Integer earnedPoints) { this.earnedPoints = earnedPoints; }
    public Integer getWeight() { return weight; }
    public void setWeight(Integer weight) { this.weight = weight; }
    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
}
