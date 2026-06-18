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
 * <p>红线：金额 {@link Money}（BigDecimal HALF_UP），可逐行审。
 *
 * <p><b>S6h 平行结转分步法</b>（{@link #parallelCarryForward}）：各步骤<b>不结转半成品成本</b>，只计算本步骤生产费用中
 * 应计入<b>产成品</b>的份额——本步份额 = 本步费用 × 产成品产量 ÷ (产成品产量 + 本步广义在产品约当)，
 * 广义在产品 = 本步尚未完工 + 已转入以后步骤但月末仍未最终完工的部分（约当产量，按层给定）。
 * 各步份额<b>平行汇总</b>得产成品总成本（按成本项目可分项汇总）。两层约当沿用逐步法口径：
 * 材料层（一次投入，广义在产品约当=数量）与加工层（人工+制造费用，按加工完工度折算）。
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

    // ============================ S6h 平行结转分步法 ============================

    /**
     * 平行结转法的生产步骤：只给本步费用 + 本步广义在产品约当（材料层/加工层），不涉及半成品转入转出。
     * @param name 步骤名
     * @param directMaterial 本步直接材料（一次投入，材料层）
     * @param directLabor 本步直接人工（加工层）
     * @param manufacturingOverhead 本步制造费用（加工层）
     * @param broadWipMaterialEquiv 本步广义在产品<b>材料层</b>约当产量（材料一次投入按数量计）
     * @param broadWipProcessingEquiv 本步广义在产品<b>加工层</b>约当产量（已按加工完工度折算）
     */
    public record ParallelStep(String name, Money directMaterial, Money directLabor, Money manufacturingOverhead,
                               BigDecimal broadWipMaterialEquiv, BigDecimal broadWipProcessingEquiv) {}

    /** 平行结转法单步结果：本步计入产成品的份额（材料/加工分项 + 合计）与留存广义在产品。 */
    public record ParallelStepResult(String name, Money toFinishedMaterial, Money toFinishedProcessing,
                                     Money toFinishedShare, Money broadWipCost) {}

    /** 平行结转法整题结果：各步份额明细 + 产成品总成本（各步份额平行汇总）/ 单位成本。 */
    public record ParallelResult(List<ParallelStepResult> steps, Money finishedGoodsCost, Money finishedUnitCost) {}

    /**
     * 平行结转分步法：各步骤平行计算本步费用计入产成品的份额，汇总得产成品成本。
     * @param steps 生产步骤（顺序仅用于展示，不结转半成品）
     * @param finishedGoodsQuantity 本月最终完工产成品产量（全步骤共用）
     */
    public static ParallelResult parallelCarryForward(List<ParallelStep> steps, BigDecimal finishedGoodsQuantity) {
        validateParallel(steps, finishedGoodsQuantity);
        List<ParallelStepResult> out = new ArrayList<>();
        Money finishedGoods = Money.ZERO;
        for (ParallelStep s : steps) {
            // 材料层（一次投入）与加工层各按 产成品产量 ÷ (产成品产量 + 本步广义在产品约当) 取计入产成品份额
            Money toFinMat = shareToFinished(s.directMaterial(), finishedGoodsQuantity, s.broadWipMaterialEquiv());
            Money procPool = s.directLabor().add(s.manufacturingOverhead());
            Money toFinProc = shareToFinished(procPool, finishedGoodsQuantity, s.broadWipProcessingEquiv());

            Money toFin = toFinMat.add(toFinProc);
            Money stepCost = s.directMaterial().add(procPool);
            Money broadWip = stepCost.subtract(toFin);               // 守恒：本步费用 − 计入产成品 = 留存广义在产品
            out.add(new ParallelStepResult(s.name(), toFinMat, toFinProc, toFin, broadWip));
            finishedGoods = finishedGoods.add(toFin);
        }
        Money unit = finishedGoodsQuantity.signum() == 0 ? Money.ZERO
                : new Money(finishedGoods.value().divide(finishedGoodsQuantity, 2, RoundingMode.HALF_UP));
        return new ParallelResult(out, finishedGoods, unit);
    }

    /** 某成本层计入产成品份额 = 层金额 × 产成品产量 ÷ (产成品产量 + 广义在产品约当)；分母为 0 时全计产成品。 */
    private static Money shareToFinished(Money layer, BigDecimal finishedQty, BigDecimal broadWipEquiv) {
        BigDecimal denom = finishedQty.add(broadWipEquiv);
        if (denom.signum() == 0) return layer;
        return new Money(layer.value().multiply(finishedQty).divide(denom, 2, RoundingMode.HALF_UP));
    }

    private static void validateParallel(List<ParallelStep> steps, BigDecimal finishedGoodsQuantity) {
        if (steps == null || steps.isEmpty()) throw new IllegalArgumentException("平行结转法至少需要一个步骤");
        if (finishedGoodsQuantity == null || finishedGoodsQuantity.signum() < 0)
            throw new IllegalArgumentException("产成品产量不能为负");
        for (ParallelStep s : steps) {
            if (s.directMaterial() == null || s.directMaterial().isNegative()
                    || s.directLabor() == null || s.directLabor().isNegative()
                    || s.manufacturingOverhead() == null || s.manufacturingOverhead().isNegative())
                throw new IllegalArgumentException("步骤费用不能为负：" + s.name());
            if (s.broadWipMaterialEquiv() == null || s.broadWipMaterialEquiv().signum() < 0
                    || s.broadWipProcessingEquiv() == null || s.broadWipProcessingEquiv().signum() < 0)
                throw new IllegalArgumentException("广义在产品约当产量不能为负：" + s.name());
        }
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
