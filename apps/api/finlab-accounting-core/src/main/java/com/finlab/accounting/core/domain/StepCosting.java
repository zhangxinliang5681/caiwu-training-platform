package com.finlab.accounting.core.domain;

import com.finlab.common.Money;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/**
 * S6f 分步法成本核算白盒引擎（纯 Java）：逐步结转法（综合结转半成品）。
 *
 * <p>多工序顺序生产：每个步骤的"上一步转入半成品成本 + 本步骤费用"为待分配成本池，
 * 按约当产量在"完工(转出/产成品)"与"月末在产品"间划分；本步完工成本转入下一步，末步完工=产成品成本。
 * <p>约当分两层：<b>转入半成品 + 本步直接材料</b>视为步骤起点一次投入（在产品完工度按 1 计）；
 * <b>本步加工费(直接人工+制造费用)</b>按在产品加工完工度计。守恒：完工 + 在产品 = 成本池。
 * <p>红线：金额 {@link Money}（BigDecimal HALF_UP），可逐行审。平行结转法（按产成品份额）留后续子切片。
 */
public final class StepCosting {
    private StepCosting() {}

    /**
     * 生产步骤（工序/车间），按列表顺序结转。
     * @param name 步骤名
     * @param directMaterial 本步直接材料（一次投入）
     * @param directLabor 本步直接人工
     * @param manufacturingOverhead 本步制造费用（已分配到本步的金额）
     * @param completedQuantity 本步完工（转出半成品/产成品）数量
     * @param wipQuantity 本步月末在产品数量
     * @param wipCompletionRate 在产品加工完工程度 0..1（转入+材料层按 1 计）
     */
    public record Step(String name, Money directMaterial, Money directLabor, Money manufacturingOverhead,
                       BigDecimal completedQuantity, BigDecimal wipQuantity, BigDecimal wipCompletionRate) {}

    /** 单步结果。 */
    public record StepResult(String name, Money transferIn, Money stepCost, Money totalPool,
                             Money finishedCost, Money wipCost, Money unitTransfer) {}

    /** 整题结果：各步明细 + 产成品总成本/单位成本（末步完工）。 */
    public record Result(List<StepResult> steps, Money finishedGoodsCost, Money finishedUnitCost) {}

    public static Result sequentialCarryForward(List<Step> steps) {
        validate(steps);
        List<StepResult> out = new ArrayList<>();
        Money transferIn = Money.ZERO;
        Money finishedGoods = Money.ZERO, finishedUnit = Money.ZERO;
        for (int i = 0; i < steps.size(); i++) {
            Step s = steps.get(i);
            Money stepCost = s.directMaterial().add(s.directLabor()).add(s.manufacturingOverhead());
            Money pool = transferIn.add(stepCost);

            // 一次投入层（转入半成品 + 本步材料，在产品完工度=1）
            Money startLayer = transferIn.add(s.directMaterial());
            Money startFinished = layerFinished(startLayer, s.completedQuantity(), s.wipQuantity(), BigDecimal.ONE);
            // 加工层（人工 + 制造费用，按加工完工度）
            Money procLayer = s.directLabor().add(s.manufacturingOverhead());
            Money procFinished = layerFinished(procLayer, s.completedQuantity(), s.wipQuantity(), s.wipCompletionRate());

            Money finished = startFinished.add(procFinished);
            Money wip = pool.subtract(finished);                   // 守恒：池 − 完工
            Money unit = s.completedQuantity().signum() == 0 ? Money.ZERO
                    : new Money(finished.value().divide(s.completedQuantity(), 2, RoundingMode.HALF_UP));

            out.add(new StepResult(s.name(), transferIn, stepCost, pool, finished, wip, unit));
            transferIn = finished;                                  // 本步完工转下一步
            if (i == steps.size() - 1) { finishedGoods = finished; finishedUnit = unit; }
        }
        return new Result(out, finishedGoods, finishedUnit);
    }

    /** 某成本层完工部分 = 层金额 × 完工量 ÷ 约当量（约当量=完工量+在产量×完工度；约当为 0 时全归完工）。 */
    private static Money layerFinished(Money layer, BigDecimal completedQty, BigDecimal wipQty, BigDecimal rate) {
        BigDecimal equiv = completedQty.add(wipQty.multiply(rate));
        if (equiv.signum() == 0) return layer;
        return new Money(layer.value().multiply(completedQty).divide(equiv, 2, RoundingMode.HALF_UP));
    }

    private static void validate(List<Step> steps) {
        if (steps == null || steps.isEmpty()) throw new IllegalArgumentException("分步法至少需要一个步骤");
        for (Step s : steps) {
            if (s.directMaterial() == null || s.directMaterial().isNegative()
                    || s.directLabor() == null || s.directLabor().isNegative()
                    || s.manufacturingOverhead() == null || s.manufacturingOverhead().isNegative())
                throw new IllegalArgumentException("步骤费用不能为负：" + s.name());
            if (s.completedQuantity() == null || s.completedQuantity().signum() < 0
                    || s.wipQuantity() == null || s.wipQuantity().signum() < 0)
                throw new IllegalArgumentException("步骤产量不能为负：" + s.name());
            if (s.wipCompletionRate() == null || s.wipCompletionRate().signum() < 0
                    || s.wipCompletionRate().compareTo(BigDecimal.ONE) > 0)
                throw new IllegalArgumentException("加工完工程度须在 0..1：" + s.name());
        }
    }
}
