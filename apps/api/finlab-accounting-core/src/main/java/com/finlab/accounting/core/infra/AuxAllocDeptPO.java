package com.finlab.accounting.core.infra;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.math.BigDecimal;

/** 辅助生产车间持久化对象。 */
@TableName("aux_alloc_dept")
public class AuxAllocDeptPO {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long tenantId;
    private Long taskId;
    private Integer seq;
    private String name;
    private BigDecimal directCost;
    private BigDecimal totalSupply;
    private BigDecimal plannedUnitPrice;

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
    public BigDecimal getDirectCost() { return directCost; }
    public void setDirectCost(BigDecimal directCost) { this.directCost = directCost; }
    public BigDecimal getTotalSupply() { return totalSupply; }
    public void setTotalSupply(BigDecimal totalSupply) { this.totalSupply = totalSupply; }
    public BigDecimal getPlannedUnitPrice() { return plannedUnitPrice; }
    public void setPlannedUnitPrice(BigDecimal plannedUnitPrice) { this.plannedUnitPrice = plannedUnitPrice; }
}
