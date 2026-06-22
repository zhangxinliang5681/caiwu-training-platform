package com.finlab.accounting.api.dto;

import com.finlab.common.Money;

import java.math.BigDecimal;

/**
 * 分步法——单个生产步骤（工序/车间）（S6f 逐步结转 + S6h 平行结转）。
 *
 * @param name 步骤名（工序/车间）
 * @param directMaterial 本步直接材料（一次投入，与上一步转入半成品同视为完工度 1 的成本层）
 * @param directLabor 本步直接人工
 * @param manufacturingOverhead 本步制造费用（已分配到本步的金额）
 * @param completedQuantity 本步完工（转出半成品/末步产成品）数量（逐步结转法用）
 * @param wipQuantity 本步月末在产品数量（逐步结转法用）
 * @param wipCompletionRate 在产品加工完工程度 0..1（逐步结转加工层按此计；转入+材料层按 1 计）
 * @param broadWipMaterialEquiv 本步广义在产品<b>材料层</b>约当产量（仅平行结转法 PARALLEL 用，材料一次投入按数量计；缺省 0）
 * @param broadWipProcessingEquiv 本步广义在产品<b>加工层</b>约当产量（仅平行结转法 PARALLEL 用，已按加工完工度折算；缺省 0）
 */
public record StepDto(String name, Money directMaterial, Money directLabor, Money manufacturingOverhead,
                      BigDecimal completedQuantity, BigDecimal wipQuantity, BigDecimal wipCompletionRate,
                      BigDecimal broadWipMaterialEquiv, BigDecimal broadWipProcessingEquiv) {

    /** 向后兼容构造（S6f 逐步结转法旧调用）：平行结转法广义在产品约当默认 0。 */
    public StepDto(String name, Money directMaterial, Money directLabor, Money manufacturingOverhead,
                   BigDecimal completedQuantity, BigDecimal wipQuantity, BigDecimal wipCompletionRate) {
        this(name, directMaterial, directLabor, manufacturingOverhead,
                completedQuantity, wipQuantity, wipCompletionRate, BigDecimal.ZERO, BigDecimal.ZERO);
    }
}
