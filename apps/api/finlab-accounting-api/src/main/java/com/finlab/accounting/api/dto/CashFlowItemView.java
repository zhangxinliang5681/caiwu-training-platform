package com.finlab.accounting.api.dto;

/** 现金流量项目字典视图（id 供凭证录入挂接现金流量项目）。 */
public record CashFlowItemView(Long id, String code, String name, String activity) {}
