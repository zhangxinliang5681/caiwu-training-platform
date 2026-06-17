package com.finlab.accounting.api.dto;

import com.finlab.common.Money;

import java.util.List;

/**
 * 成本核算题（品种法，S6a）。
 *
 * @param period 会计期间 yyyy-MM
 * @param title 题目标题
 * @param method 成本计算方法（S6a 固定 VARIETY 品种法）
 * @param mode 训练模式 PRACTICE/EXAM
 * @param allocationBasis 制造费用分配标准（S6b：LABOR_HOURS/MACHINE_HOURS/OUTPUT/DIRECT_LABOR_COST/DIRECT_MATERIAL_COST；缺省 LABOR_HOURS）
 * @param wipMethod 完工/在产品划分方法（S6d：NOT_COUNT/EQUIVALENT_UNITS/MATERIAL_ONLY/FIXED_WIP；缺省 EQUIVALENT_UNITS）
 * @param totalOverhead 待分配制造费用总额
 * @param products 产品集合
 */
public record CostTaskDto(String period, String title, String method, String mode, String allocationBasis,
                          String wipMethod, Money totalOverhead, List<CostProductDto> products) {}
