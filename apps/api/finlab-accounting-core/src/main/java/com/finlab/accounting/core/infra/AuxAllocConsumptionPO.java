package com.finlab.accounting.core.infra;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.math.BigDecimal;

/** 辅助生产耗用矩阵行持久化对象。 */
@TableName("aux_alloc_consumption")
public class AuxAllocConsumptionPO {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long tenantId;
    private Long taskId;
    private String fromDept;
    private String toConsumer;
    private Boolean isBasic;
    private BigDecimal qty;
    private Integer seq;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getTenantId() { return tenantId; }
    public void setTenantId(Long tenantId) { this.tenantId = tenantId; }
    public Long getTaskId() { return taskId; }
    public void setTaskId(Long taskId) { this.taskId = taskId; }
    public String getFromDept() { return fromDept; }
    public void setFromDept(String fromDept) { this.fromDept = fromDept; }
    public String getToConsumer() { return toConsumer; }
    public void setToConsumer(String toConsumer) { this.toConsumer = toConsumer; }
    public Boolean getIsBasic() { return isBasic; }
    public void setIsBasic(Boolean isBasic) { this.isBasic = isBasic; }
    public BigDecimal getQty() { return qty; }
    public void setQty(BigDecimal qty) { this.qty = qty; }
    public Integer getSeq() { return seq; }
    public void setSeq(Integer seq) { this.seq = seq; }
}
