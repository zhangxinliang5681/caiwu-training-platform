package com.finlab.accounting.core.infra;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

/** 现金流量项目字典（平台级）持久化对象。 */
@TableName("cash_flow_item")
public class CashFlowItemPO {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String code;
    private String name;
    private String activity; // OPERATING/INVESTING/FINANCING

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getActivity() { return activity; }
    public void setActivity(String activity) { this.activity = activity; }
}
