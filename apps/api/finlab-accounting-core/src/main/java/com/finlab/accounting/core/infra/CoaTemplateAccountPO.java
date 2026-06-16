package com.finlab.accounting.core.infra;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

/** 会计科目行业模板持久化对象（平台级）。 */
@TableName("coa_template_account")
public class CoaTemplateAccountPO {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String industry;
    private String code;
    private String name;
    private String element;
    private String direction;
    private String parentCode;
    private Integer isLeaf;
    private String auxType;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getIndustry() { return industry; }
    public void setIndustry(String industry) { this.industry = industry; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getElement() { return element; }
    public void setElement(String element) { this.element = element; }
    public String getDirection() { return direction; }
    public void setDirection(String direction) { this.direction = direction; }
    public String getParentCode() { return parentCode; }
    public void setParentCode(String parentCode) { this.parentCode = parentCode; }
    public Integer getIsLeaf() { return isLeaf; }
    public void setIsLeaf(Integer isLeaf) { this.isLeaf = isLeaf; }
    public String getAuxType() { return auxType; }
    public void setAuxType(String auxType) { this.auxType = auxType; }
}
