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
 * @param completedQuotaMaterial 完工产品定额材料（仅 QUOTA_PROPORTION 定额比例法用，S6h；缺省 0）
 * @param wipQuotaMaterial 月末在产品定额材料（仅 QUOTA_PROPORTION；缺省 0）
 * @param completedQuotaHours 完工产品定额工时（仅 QUOTA_PROPORTION，人工+制造费用按此分配；缺省 0）
 * @param wipQuotaHours 月末在产品定额工时（仅 QUOTA_PROPORTION；缺省 0）
 */
public record CostProductDto(String name,
                             BigDecimal completedQuantity, BigDecimal wipQuantity,
                             BigDecimal materialCompletionRate, BigDecimal processingCompletionRate,
                             Money directMaterial, Money directLabor, BigDecimal laborHours, BigDecimal machineHours,
                             Money fixedWipCost, Money priorWipCost,
                             BigDecimal completedQuotaMaterial, BigDecimal wipQuotaMaterial,
                             BigDecimal completedQuotaHours, BigDecimal wipQuotaHours) {

    /** 向后兼容构造（S6a–S6e 旧调用）：定额比例法的四项定额默认 0。 */
    public CostProductDto(String name, BigDecimal completedQuantity, BigDecimal wipQuantity,
                          BigDecimal materialCompletionRate, BigDecimal processingCompletionRate,
                          Money directMaterial, Money directLabor, BigDecimal laborHours, BigDecimal machineHours,
                          Money fixedWipCost, Money priorWipCost) {
        this(name, completedQuantity, wipQuantity, materialCompletionRate, processingCompletionRate,
                directMaterial, directLabor, laborHours, machineHours, fixedWipCost, priorWipCost,
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);
    }
}
