package com.finlab.accounting.api.dto;

import com.finlab.common.Money;

import java.math.BigDecimal;

/**
 * 成本核算题——单产品业务参数（题目给定）。
 *
 * @param name 产品名
 * @param completedQuantity 本月完工产量
 * @param wipQuantity 月末在产品数量
 * @param materialCompletionRate 在产品材料完工程度 0..1（材料一次投入取 1）
 * @param processingCompletionRate 在产品加工完工程度 0..1（人工+制造费用用）
 * @param directMaterial 已归集直接材料
 * @param directLabor 已归集直接人工
 * @param laborHours 生产工时（制造费用分配标准之一）
 * @param machineHours 机器工时（制造费用分配标准之一，S6b；缺省 0）
 * @param fixedWipCost 月末在产品固定成本（仅 FIXED_WIP 划分方法用，S6d；缺省 0）
 * @param priorWipCost 期初在产品成本（上期转入，分批法跨期累计用，S6e；缺省 0）
 */
public record CostProductDto(String name,
                             BigDecimal completedQuantity, BigDecimal wipQuantity,
                             BigDecimal materialCompletionRate, BigDecimal processingCompletionRate,
                             Money directMaterial, Money directLabor, BigDecimal laborHours, BigDecimal machineHours,
                             Money fixedWipCost, Money priorWipCost) {}
