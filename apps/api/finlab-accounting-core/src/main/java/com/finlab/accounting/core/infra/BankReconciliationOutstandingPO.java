package com.finlab.accounting.core.infra;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.math.BigDecimal;

/** 未达账项持久化对象（随对账幂等重建）。 */
@TableName("bank_reconciliation_outstanding")
public class BankReconciliationOutstandingPO {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long reconciliationId;
    private String type;
    private String sourceSide;
    private String sourceRef;
    private String direction;
    private BigDecimal amount;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getReconciliationId() { return reconciliationId; }
    public void setReconciliationId(Long reconciliationId) { this.reconciliationId = reconciliationId; }
    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public String getSourceSide() { return sourceSide; }
    public void setSourceSide(String sourceSide) { this.sourceSide = sourceSide; }
    public String getSourceRef() { return sourceRef; }
    public void setSourceRef(String sourceRef) { this.sourceRef = sourceRef; }
    public String getDirection() { return direction; }
    public void setDirection(String direction) { this.direction = direction; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
}
