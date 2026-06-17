package com.finlab.tax.infra;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.math.BigDecimal;

/** 增值税申报题-进项明细持久化对象（仅一般纳税人）。 */
@TableName("vat_task_input")
public class VatTaskInputPO {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long tenantId;
    private Long taskId;
    private Integer seq;
    private String name;
    private BigDecimal deductibleVat;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getTenantId() { return tenantId; }
    public void setTenantId(Long tenantId) { this.tenantId = tenantId; }
    public Long getTaskId() { return taskId; }
    public void setTaskId(Long taskId) { this.taskId = taskId; }
    public Integer getSeq() { return seq; }
    public void setSeq(Integer seq) { this.seq = seq; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public BigDecimal getDeductibleVat() { return deductibleVat; }
    public void setDeductibleVat(BigDecimal deductibleVat) { this.deductibleVat = deductibleVat; }
}
