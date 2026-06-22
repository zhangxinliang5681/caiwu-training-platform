package com.finlab.accounting.core.infra;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.math.BigDecimal;

/** 成本核算题-产品参数持久化对象。 */
@TableName("cost_task_product")
public class CostTaskProductPO {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long tenantId;
    private Long taskId;
    private Integer seq;
    private String name;
    private BigDecimal completedQuantity;
    private BigDecimal wipQuantity;
    private BigDecimal materialCompletionRate;
    private BigDecimal processingCompletionRate;
    private BigDecimal directMaterial;
    private BigDecimal directLabor;
    private BigDecimal laborHours;
    private BigDecimal machineHours;
    private BigDecimal fixedWipCost;
    private BigDecimal priorWipCost;
    private BigDecimal completedQuotaMaterial;
    private BigDecimal wipQuotaMaterial;
    private BigDecimal completedQuotaHours;
    private BigDecimal wipQuotaHours;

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
    public BigDecimal getCompletedQuantity() { return completedQuantity; }
    public void setCompletedQuantity(BigDecimal completedQuantity) { this.completedQuantity = completedQuantity; }
    public BigDecimal getWipQuantity() { return wipQuantity; }
    public void setWipQuantity(BigDecimal wipQuantity) { this.wipQuantity = wipQuantity; }
    public BigDecimal getMaterialCompletionRate() { return materialCompletionRate; }
    public void setMaterialCompletionRate(BigDecimal v) { this.materialCompletionRate = v; }
    public BigDecimal getProcessingCompletionRate() { return processingCompletionRate; }
    public void setProcessingCompletionRate(BigDecimal v) { this.processingCompletionRate = v; }
    public BigDecimal getDirectMaterial() { return directMaterial; }
    public void setDirectMaterial(BigDecimal directMaterial) { this.directMaterial = directMaterial; }
    public BigDecimal getDirectLabor() { return directLabor; }
    public void setDirectLabor(BigDecimal directLabor) { this.directLabor = directLabor; }
    public BigDecimal getLaborHours() { return laborHours; }
    public void setLaborHours(BigDecimal laborHours) { this.laborHours = laborHours; }
    public BigDecimal getMachineHours() { return machineHours; }
    public void setMachineHours(BigDecimal machineHours) { this.machineHours = machineHours; }
    public BigDecimal getFixedWipCost() { return fixedWipCost; }
    public void setFixedWipCost(BigDecimal fixedWipCost) { this.fixedWipCost = fixedWipCost; }
    public BigDecimal getPriorWipCost() { return priorWipCost; }
    public void setPriorWipCost(BigDecimal priorWipCost) { this.priorWipCost = priorWipCost; }
    public BigDecimal getCompletedQuotaMaterial() { return completedQuotaMaterial; }
    public void setCompletedQuotaMaterial(BigDecimal v) { this.completedQuotaMaterial = v; }
    public BigDecimal getWipQuotaMaterial() { return wipQuotaMaterial; }
    public void setWipQuotaMaterial(BigDecimal v) { this.wipQuotaMaterial = v; }
    public BigDecimal getCompletedQuotaHours() { return completedQuotaHours; }
    public void setCompletedQuotaHours(BigDecimal v) { this.completedQuotaHours = v; }
    public BigDecimal getWipQuotaHours() { return wipQuotaHours; }
    public void setWipQuotaHours(BigDecimal v) { this.wipQuotaHours = v; }
}
