package com.finlab.accounting.core.infra;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

/** 会计科目持久化对象。 */
@TableName("account")
public class AccountPO {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long tenantId;
    private Long accountSetId;
    private String code;
    private String name;
    private String element;    // ASSET/LIABILITY/EQUITY/REVENUE/EXPENSE
    private String direction;  // DEBIT/CREDIT
    private Long parentId;
    private Integer isLeaf;
    private String auxType;     // CUSTOMER/DEPARTMENT/PROJECT，null=不支持辅助核算
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getTenantId() { return tenantId; }
    public void setTenantId(Long tenantId) { this.tenantId = tenantId; }
    public Long getAccountSetId() { return accountSetId; }
    public void setAccountSetId(Long accountSetId) { this.accountSetId = accountSetId; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getElement() { return element; }
    public void setElement(String element) { this.element = element; }
    public String getDirection() { return direction; }
    public void setDirection(String direction) { this.direction = direction; }
    public Long getParentId() { return parentId; }
    public void setParentId(Long parentId) { this.parentId = parentId; }
    public Integer getIsLeaf() { return isLeaf; }
    public void setIsLeaf(Integer isLeaf) { this.isLeaf = isLeaf; }
    public String getAuxType() { return auxType; }
    public void setAuxType(String auxType) { this.auxType = auxType; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
