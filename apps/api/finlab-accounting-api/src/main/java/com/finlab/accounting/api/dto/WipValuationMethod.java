package com.finlab.accounting.api.dto;

/**
 * 完工产品与月末在产品成本划分方法（S6d）。
 *
 * <ul>
 *   <li>{@code NOT_COUNT} 不计在产品：生产费用全部计入完工产品，在产品成本 0。</li>
 *   <li>{@code EQUIVALENT_UNITS} 约当产量法：在产品按完工程度折约当产量分摊（S6a，材料/加工各按其完工度）。</li>
 *   <li>{@code MATERIAL_ONLY} 在产品按所耗原材料计价：在产品只负担材料（按实物数量分摊），人工/制造费用全计完工。</li>
 *   <li>{@code FIXED_WIP} 在产品按固定成本计价：月末在产品成本为给定固定额，完工 = 生产费用合计 − 固定在产品成本。</li>
 *   <li>{@code QUOTA_PROPORTION} 定额比例法（S6h）：材料按定额材料消耗比例、人工与制造费用按定额工时比例，
 *       在完工产品与月末在产品间分配。完工分得 = 项目费用 × 完工定额 ÷ (完工定额 + 在产品定额)，在产品 = 余额（倒挤守恒）。</li>
 * </ul>
 */
public enum WipValuationMethod {
    NOT_COUNT, EQUIVALENT_UNITS, MATERIAL_ONLY, FIXED_WIP, QUOTA_PROPORTION;

    /** 容错解析：空/非法回退约当产量法（与 S6a 缺省一致）。 */
    public static WipValuationMethod of(String s) {
        if (s == null || s.isBlank()) return EQUIVALENT_UNITS;
        try { return valueOf(s); } catch (IllegalArgumentException e) { return EQUIVALENT_UNITS; }
    }
}
