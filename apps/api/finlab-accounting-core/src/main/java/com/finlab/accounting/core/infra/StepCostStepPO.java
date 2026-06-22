package com.finlab.accounting.core.infra;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.math.BigDecimal;

/** 分步法生产步骤持久化对象（S6f）。 */
@TableName("step_cost_step")
public class StepCostStepPO {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long tenantId;
    private Long taskId;
    private Integer seq;
    private String name;
    private BigDecimal directMaterial;
    private BigDecimal directLabor;
    private BigDecimal manufacturingOverhead;
    private BigDecimal completedQuantity;
    private BigDecimal wipQuantity;
    private BigDecimal wipCompletionRate;
    private BigDecimal broadWipMaterialEquiv;     // S6h 平行结转法：本步广义在产品材料层约当
    private BigDecimal broadWipProcessingEquiv;   // S6h 平行结转法：本步广义在产品加工层约当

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
    public BigDecimal getDirectMaterial() { return directMaterial; }
    public void setDirectMaterial(BigDecimal directMaterial) { this.directMaterial = directMaterial; }
    public BigDecimal getDirectLabor() { return directLabor; }
    public void setDirectLabor(BigDecimal directLabor) { this.directLabor = directLabor; }
    public BigDecimal getManufacturingOverhead() { return manufacturingOverhead; }
    public void setManufacturingOverhead(BigDecimal manufacturingOverhead) { this.manufacturingOverhead = manufacturingOverhead; }
    public BigDecimal getCompletedQuantity() { return completedQuantity; }
    public void setCompletedQuantity(BigDecimal completedQuantity) { this.completedQuantity = completedQuantity; }
    public BigDecimal getWipQuantity() { return wipQuantity; }
    public void setWipQuantity(BigDecimal wipQuantity) { this.wipQuantity = wipQuantity; }
    public BigDecimal getWipCompletionRate() { return wipCompletionRate; }
    public void setWipCompletionRate(BigDecimal wipCompletionRate) { this.wipCompletionRate = wipCompletionRate; }
    public BigDecimal getBroadWipMaterialEquiv() { return broadWipMaterialEquiv; }
    public void setBroadWipMaterialEquiv(BigDecimal v) { this.broadWipMaterialEquiv = v; }
    public BigDecimal getBroadWipProcessingEquiv() { return broadWipProcessingEquiv; }
    public void setBroadWipProcessingEquiv(BigDecimal v) { this.broadWipProcessingEquiv = v; }
}
