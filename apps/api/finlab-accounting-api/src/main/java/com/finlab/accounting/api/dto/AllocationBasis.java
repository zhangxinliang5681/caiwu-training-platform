package com.finlab.accounting.api.dto;

import java.math.BigDecimal;

/**
 * 制造费用分配标准（S6b）：决定按哪种口径把制造费用分摊到各产品。
 *
 * <p>纯函数 {@link #baseOf}（无副作用、可单测）把各口径映射为"分配标准取值"，核算引擎只按此数值比例分配，
 * 与"哪种标准"解耦（守白盒可审：分配口径集中一处）。
 * <ul>
 *   <li>{@code LABOR_HOURS} 生产工时</li>
 *   <li>{@code MACHINE_HOURS} 机器工时</li>
 *   <li>{@code OUTPUT} 产量（本月完工产量 + 月末在产品数量）</li>
 *   <li>{@code DIRECT_LABOR_COST} 直接人工成本</li>
 *   <li>{@code DIRECT_MATERIAL_COST} 直接材料成本</li>
 * </ul>
 */
public enum AllocationBasis {
    LABOR_HOURS, MACHINE_HOURS, OUTPUT, DIRECT_LABOR_COST, DIRECT_MATERIAL_COST;

    /** 取该产品在本分配标准下的分配基数（各入参为产品原始数据，缺省按 0 处理）。 */
    public BigDecimal baseOf(BigDecimal laborHours, BigDecimal machineHours, BigDecimal completedQuantity,
                             BigDecimal wipQuantity, BigDecimal directLabor, BigDecimal directMaterial) {
        return switch (this) {
            case LABOR_HOURS -> nz(laborHours);
            case MACHINE_HOURS -> nz(machineHours);
            case OUTPUT -> nz(completedQuantity).add(nz(wipQuantity));
            case DIRECT_LABOR_COST -> nz(directLabor);
            case DIRECT_MATERIAL_COST -> nz(directMaterial);
        };
    }

    private static BigDecimal nz(BigDecimal v) { return v == null ? BigDecimal.ZERO : v; }

    /** 容错解析：空/非法回退生产工时（与 S6a 缺省一致）。 */
    public static AllocationBasis of(String s) {
        if (s == null || s.isBlank()) return LABOR_HOURS;
        try { return valueOf(s); } catch (IllegalArgumentException e) { return LABOR_HOURS; }
    }
}
