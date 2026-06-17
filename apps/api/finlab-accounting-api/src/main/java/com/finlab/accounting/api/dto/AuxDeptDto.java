package com.finlab.accounting.api.dto;

import com.finlab.common.Money;

import java.math.BigDecimal;

/**
 * 辅助生产费用分配——单个辅助生产车间（S6c）。
 *
 * @param name 车间名（同时作为劳务名，与耗用矩阵的键对应）
 * @param directCost 本月归集（待分配）费用
 * @param totalSupply 总供应劳务量（对辅助 + 对基本，全部）
 * @param plannedUnitPrice 计划单价（仅计划成本分配法 PLANNED 用，其余可空）
 */
public record AuxDeptDto(String name, Money directCost, BigDecimal totalSupply, BigDecimal plannedUnitPrice) {}
