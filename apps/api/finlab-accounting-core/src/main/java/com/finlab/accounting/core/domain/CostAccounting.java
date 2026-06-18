package com.finlab.accounting.core.domain;

import com.finlab.accounting.api.dto.WipValuationMethod;
import com.finlab.common.Money;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/**
 * S6a 成本核算实训白盒引擎：品种法成本计算（纯 Java，不依赖 Spring/DB，可单测）。
 *
 * <p>红线：涉钱/分配/结转必须确定性、可逐行审；金额 {@link Money}（BigDecimal，2 位 HALF_UP），严禁 float/double。
 * 同一引擎既用于"算标准答案"又用于派生判分标准（{@link CostAccountingGrading}），零口径漂移。
 *
 * <p>计算链（一道品种法题）：
 * <ol>
 *   <li><b>制造费用分配</b>：分配率 = 制造费用总额 ÷ Σ生产工时；各产品分得 = 工时 × 分配率，
 *       逐产品按比例计算并 <b>末位倒挤尾差</b>，保证 Σ分配额 ≡ 待分配制造费用（守恒）。</li>
 *   <li><b>生产费用合计</b>：各产品 = 直接材料 + 直接人工 + 分得制造费用，按成本项目保留。</li>
 *   <li><b>约当产量法完工/在产品划分</b>：按成本项目分别折算约当产量
 *       （材料用材料完工程度，人工/制造费用用加工完工程度），完工成本按比例算、
 *       在产品成本 = 项目合计 − 完工成本（保证两段之和 ≡ 项目合计）。完工程度=0 或在产品=0 即退化为"不计在产品"。</li>
 *   <li><b>产品成本计算单</b>：完工产品总成本 / 月末在产品总成本 / 完工单位成本。</li>
 *   <li><b>结转</b>：完工产品成本合计（借 库存商品 / 贷 生产成本，过账由上层服务走 S1 凭证引擎）。</li>
 * </ol>
 */
public final class CostAccounting {
    private CostAccounting() {}

    /** 制造费用分配额按比例计算所用的中间精度（避免逐步舍入误差累积；最终金额仍归 2 位）。 */
    private static final int RATE_SCALE = 6;

    /** 成本项目。 */
    public enum CostItem { DIRECT_MATERIAL, DIRECT_LABOR, MANUFACTURING_OVERHEAD }

    /**
     * 单产品业务参数（题目给定）。
     * @param name 产品名
     * @param completedQuantity 本月完工产量
     * @param wipQuantity 月末在产品数量
     * @param materialCompletionRate 在产品材料完工程度 0..1（材料一次投入时取 1）
     * @param processingCompletionRate 在产品加工完工程度 0..1（人工+制造费用用）
     * @param directMaterial 已归集直接材料
     * @param directLabor 已归集直接人工
     * @param allocationBase 制造费用分配标准的取值（按选定标准映射：生产工时/机器工时/产量/直接人工/直接材料；
     *                       基准语义在 accounting-api {@code AllocationBasis}，引擎只按此数值比例分配，与"哪种标准"解耦）
     */
    public record CostProduct(String name,
                              BigDecimal completedQuantity, BigDecimal wipQuantity,
                              BigDecimal materialCompletionRate, BigDecimal processingCompletionRate,
                              Money directMaterial, Money directLabor, BigDecimal allocationBase,
                              Money fixedWipCost, Money priorWipCost,
                              BigDecimal completedQuotaMaterial, BigDecimal wipQuotaMaterial,
                              BigDecimal completedQuotaHours, BigDecimal wipQuotaHours) {
        /** 向后兼容构造：在产品固定成本 + 期初在产品成本 + 定额（定额比例法用）默认 0。 */
        public CostProduct(String name, BigDecimal completedQuantity, BigDecimal wipQuantity,
                           BigDecimal materialCompletionRate, BigDecimal processingCompletionRate,
                           Money directMaterial, Money directLabor, BigDecimal allocationBase) {
            this(name, completedQuantity, wipQuantity, materialCompletionRate, processingCompletionRate,
                    directMaterial, directLabor, allocationBase, Money.ZERO, Money.ZERO,
                    BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);
        }
        /** 向后兼容构造：期初在产品成本 + 定额默认 0（仅 FIXED_WIP 用 fixedWipCost）。 */
        public CostProduct(String name, BigDecimal completedQuantity, BigDecimal wipQuantity,
                           BigDecimal materialCompletionRate, BigDecimal processingCompletionRate,
                           Money directMaterial, Money directLabor, BigDecimal allocationBase, Money fixedWipCost) {
            this(name, completedQuantity, wipQuantity, materialCompletionRate, processingCompletionRate,
                    directMaterial, directLabor, allocationBase, fixedWipCost, Money.ZERO,
                    BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);
        }
        /** 向后兼容构造：定额默认 0（分批法跨期累计用 priorWipCost）。 */
        public CostProduct(String name, BigDecimal completedQuantity, BigDecimal wipQuantity,
                           BigDecimal materialCompletionRate, BigDecimal processingCompletionRate,
                           Money directMaterial, Money directLabor, BigDecimal allocationBase,
                           Money fixedWipCost, Money priorWipCost) {
            this(name, completedQuantity, wipQuantity, materialCompletionRate, processingCompletionRate,
                    directMaterial, directLabor, allocationBase, fixedWipCost, priorWipCost,
                    BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);
        }
        /** 定额比例法构造：基础参数 + 完工/在产品的定额材料与定额工时（其余固定/期初成本默认 0）。 */
        public static CostProduct quota(String name, BigDecimal completedQuantity, BigDecimal wipQuantity,
                                        Money directMaterial, Money directLabor, BigDecimal allocationBase,
                                        BigDecimal completedQuotaMaterial, BigDecimal wipQuotaMaterial,
                                        BigDecimal completedQuotaHours, BigDecimal wipQuotaHours) {
            return new CostProduct(name, completedQuantity, wipQuantity, BigDecimal.ZERO, BigDecimal.ZERO,
                    directMaterial, directLabor, allocationBase, Money.ZERO, Money.ZERO,
                    completedQuotaMaterial, wipQuotaMaterial, completedQuotaHours, wipQuotaHours);
        }
    }

    /** 一道成本核算题：产品集合 + 待分配制造费用总额 + 完工/在产品划分方法。 */
    public record CostCase(List<CostProduct> products, Money totalOverhead, WipValuationMethod wipMethod) {
        /** 向后兼容构造：划分方法默认约当产量法（S6a 缺省）。 */
        public CostCase(List<CostProduct> products, Money totalOverhead) {
            this(products, totalOverhead, WipValuationMethod.EQUIVALENT_UNITS);
        }
    }

    /** 单成本项目的完工/在产品划分结果。 */
    public record ItemSplit(CostItem item, Money totalCost, Money finishedCost, Money wipCost) {}

    /** 单产品成本计算结果（成本计算单一行）。 */
    public record ProductCostResult(String name, Money allocatedOverhead, List<ItemSplit> splits,
                                    Money finishedTotal, Money wipTotal, Money unitCost) {}

    /** 整题计算结果（= 标准答案）。 */
    public record CostResult(BigDecimal overheadRate, List<ProductCostResult> products, Money carryForwardAmount) {}

    public static CostResult compute(CostCase c) {
        validate(c);

        BigDecimal totalBase = c.products().stream()
                .map(CostProduct::allocationBase).reduce(BigDecimal.ZERO, BigDecimal::add);

        // 分配率（展示用，多位精度）；分配标准合计为 0 时制造费用必为 0（已校验），率取 0。
        BigDecimal rate = totalBase.signum() == 0 ? BigDecimal.ZERO
                : c.totalOverhead().value().divide(totalBase, RATE_SCALE, RoundingMode.HALF_UP);

        // ① 制造费用分配：逐产品按分配标准比例算，末位倒挤尾差保证守恒
        List<Money> allocated = allocateOverhead(c, totalBase);

        List<ProductCostResult> results = new ArrayList<>();
        Money carry = Money.ZERO;
        for (int i = 0; i < c.products().size(); i++) {
            CostProduct p = c.products().get(i);
            Money oh = allocated.get(i);

            // ②③ 各成本项目完工/在产品划分（按选定方法）
            List<ItemSplit> splits = splitProduct(p, oh, c.wipMethod());
            ItemSplit material = splits.get(0), labor = splits.get(1), overhead = splits.get(2);

            Money finishedTotal = material.finishedCost().add(labor.finishedCost()).add(overhead.finishedCost());
            Money wipTotal = material.wipCost().add(labor.wipCost()).add(overhead.wipCost());
            // 分批法跨期累计：期初在产品成本（上期转入）——批次完工则计入完工成本，未完工则继续留存转下期
            Money prior = p.priorWipCost() == null ? Money.ZERO : p.priorWipCost();
            if (!prior.isZero()) {
                if (p.wipQuantity().signum() == 0) finishedTotal = finishedTotal.add(prior);
                else wipTotal = wipTotal.add(prior);
            }
            Money unitCost = p.completedQuantity().signum() == 0 ? Money.ZERO
                    : new Money(finishedTotal.value().divide(p.completedQuantity(), 2, RoundingMode.HALF_UP));

            results.add(new ProductCostResult(p.name(), oh, List.of(material, labor, overhead),
                    finishedTotal, wipTotal, unitCost));
            carry = carry.add(finishedTotal);
        }
        return new CostResult(rate, results, carry);
    }

    /** 制造费用按分配标准比例分配；最后一个产品吸收尾差，使 Σ分配额 ≡ 待分配制造费用。 */
    private static List<Money> allocateOverhead(CostCase c, BigDecimal totalBase) {
        List<Money> out = new ArrayList<>();
        Money assigned = Money.ZERO;
        for (int i = 0; i < c.products().size(); i++) {
            CostProduct p = c.products().get(i);
            Money share;
            if (i == c.products().size() - 1) {
                share = c.totalOverhead().subtract(assigned);            // 末位倒挤
            } else if (totalBase.signum() == 0) {
                share = Money.ZERO;
            } else {
                BigDecimal v = c.totalOverhead().value()
                        .multiply(p.allocationBase())
                        .divide(totalBase, 2, RoundingMode.HALF_UP);
                share = new Money(v);
                assigned = assigned.add(share);
            }
            out.add(share);
        }
        return out;
    }

    /**
     * 按选定方法把某产品三个成本项目（材料/人工/制造费用）在完工与在产品间划分，返回 [材料, 人工, 制造费用]。
     * <ul>
     *   <li>NOT_COUNT 不计在产品：全部计完工。</li>
     *   <li>EQUIVALENT_UNITS 约当产量法：各项按其完工程度折约当产量。</li>
     *   <li>MATERIAL_ONLY 在产品按所耗原材料：材料按实物数量分摊给在产品，人工/制造费用全计完工。</li>
     *   <li>FIXED_WIP 在产品按固定成本：在产品成本=给定固定额（按各项金额比例摊回、末项倒挤），完工=合计−固定额。</li>
     * </ul>
     */
    private static List<ItemSplit> splitProduct(CostProduct p, Money overhead, WipValuationMethod method) {
        Money mat = p.directMaterial(), lab = p.directLabor();
        BigDecimal cq = p.completedQuantity(), wq = p.wipQuantity();
        return switch (method) {
            case NOT_COUNT -> List.of(
                    allFinished(CostItem.DIRECT_MATERIAL, mat),
                    allFinished(CostItem.DIRECT_LABOR, lab),
                    allFinished(CostItem.MANUFACTURING_OVERHEAD, overhead));
            case EQUIVALENT_UNITS -> List.of(
                    splitEquiv(CostItem.DIRECT_MATERIAL, mat, cq, wq, p.materialCompletionRate()),
                    splitEquiv(CostItem.DIRECT_LABOR, lab, cq, wq, p.processingCompletionRate()),
                    splitEquiv(CostItem.MANUFACTURING_OVERHEAD, overhead, cq, wq, p.processingCompletionRate()));
            case MATERIAL_ONLY -> List.of(
                    splitEquiv(CostItem.DIRECT_MATERIAL, mat, cq, wq, BigDecimal.ONE), // 材料按实物数量(完工度=1)
                    allFinished(CostItem.DIRECT_LABOR, lab),                            // 加工费全计完工
                    allFinished(CostItem.MANUFACTURING_OVERHEAD, overhead));
            case FIXED_WIP -> fixedWipSplit(mat, lab, overhead, p.fixedWipCost());
            case QUOTA_PROPORTION -> List.of(
                    splitQuota(CostItem.DIRECT_MATERIAL, mat, p.completedQuotaMaterial(), p.wipQuotaMaterial()), // 材料按定额材料
                    splitQuota(CostItem.DIRECT_LABOR, lab, p.completedQuotaHours(), p.wipQuotaHours()),           // 人工按定额工时
                    splitQuota(CostItem.MANUFACTURING_OVERHEAD, overhead, p.completedQuotaHours(), p.wipQuotaHours())); // 制造费用按定额工时
        };
    }

    /**
     * 定额比例法：按定额（材料用定额材料消耗、加工费用用定额工时）在完工与在产品间分配。
     * 完工分得 = 项目费用 × 完工定额 ÷ (完工定额 + 在产品定额)，在产品 = 项目费用 − 完工（倒挤守恒）。
     * 定额合计为 0 时全部归完工，避免除零。
     */
    private static ItemSplit splitQuota(CostItem item, Money itemTotal,
                                        BigDecimal finishedQuota, BigDecimal wipQuota) {
        BigDecimal totalQuota = finishedQuota.add(wipQuota);
        Money finished, wip;
        if (totalQuota.signum() == 0) {
            finished = itemTotal;
            wip = Money.ZERO;
        } else {
            BigDecimal f = itemTotal.value().multiply(finishedQuota)
                    .divide(totalQuota, 2, RoundingMode.HALF_UP);
            finished = new Money(f);
            wip = itemTotal.subtract(finished);
        }
        return new ItemSplit(item, itemTotal, finished, wip);
    }

    /** 整项计入完工，在产品 0。 */
    private static ItemSplit allFinished(CostItem item, Money itemTotal) {
        return new ItemSplit(item, itemTotal, itemTotal, Money.ZERO);
    }

    /** 在产品按固定成本：固定额按各项金额比例摊回（末项倒挤），完工=项目合计−在产品额。 */
    private static List<ItemSplit> fixedWipSplit(Money mat, Money lab, Money oh, Money fixedWip) {
        Money sum = mat.add(lab).add(oh);
        Money wipTotal = fixedWip == null ? Money.ZERO : fixedWip;
        if (wipTotal.compareTo(sum) > 0) wipTotal = sum;                  // 不超过生产费用合计
        CostItem[] items = {CostItem.DIRECT_MATERIAL, CostItem.DIRECT_LABOR, CostItem.MANUFACTURING_OVERHEAD};
        Money[] totals = {mat, lab, oh};
        List<ItemSplit> out = new ArrayList<>();
        Money assignedWip = Money.ZERO;
        for (int i = 0; i < 3; i++) {
            Money wip;
            if (i == 2) {
                wip = wipTotal.subtract(assignedWip);                    // 末项倒挤
            } else if (sum.isZero()) {
                wip = Money.ZERO;
            } else {
                wip = new Money(wipTotal.value().multiply(totals[i].value())
                        .divide(sum.value(), 2, RoundingMode.HALF_UP));
                assignedWip = assignedWip.add(wip);
            }
            out.add(new ItemSplit(items[i], totals[i], totals[i].subtract(wip), wip));
        }
        return out;
    }

    /**
     * 约当产量法把某成本项目在完工产品与月末在产品间划分。
     * 约当总量 = 完工产量 + 在产品数量 × 完工程度；完工成本按比例算，在产品成本 = 项目合计 − 完工成本。
     * 约当总量为 0（无产出）时全部归完工，避免除零。
     */
    private static ItemSplit splitEquiv(CostItem item, Money itemTotal,
                                   BigDecimal completedQty, BigDecimal wipQty, BigDecimal completionRate) {
        BigDecimal wipEquiv = wipQty.multiply(completionRate);
        BigDecimal totalEquiv = completedQty.add(wipEquiv);
        Money finished, wip;
        if (totalEquiv.signum() == 0) {
            finished = itemTotal;
            wip = Money.ZERO;
        } else {
            BigDecimal f = itemTotal.value().multiply(completedQty)
                    .divide(totalEquiv, 2, RoundingMode.HALF_UP);
            finished = new Money(f);
            wip = itemTotal.subtract(finished);
        }
        return new ItemSplit(item, itemTotal, finished, wip);
    }

    private static void validate(CostCase c) {
        if (c == null || c.products() == null || c.products().isEmpty())
            throw new IllegalArgumentException("成本核算题至少需要一个产品");
        if (c.totalOverhead() == null || c.totalOverhead().isNegative())
            throw new IllegalArgumentException("待分配制造费用不能为负");
        BigDecimal totalBase = BigDecimal.ZERO;
        for (CostProduct p : c.products()) {
            requireNonNeg(p.completedQuantity(), "完工产量");
            requireNonNeg(p.wipQuantity(), "在产品数量");
            requireRate(p.materialCompletionRate(), "材料完工程度");
            requireRate(p.processingCompletionRate(), "加工完工程度");
            requireNonNeg(p.allocationBase(), "制造费用分配标准");
            if (p.directMaterial() == null || p.directMaterial().isNegative())
                throw new IllegalArgumentException("直接材料不能为负");
            if (p.directLabor() == null || p.directLabor().isNegative())
                throw new IllegalArgumentException("直接人工不能为负");
            if (p.fixedWipCost() != null && p.fixedWipCost().isNegative())
                throw new IllegalArgumentException("在产品固定成本不能为负");
            if (p.priorWipCost() != null && p.priorWipCost().isNegative())
                throw new IllegalArgumentException("期初在产品成本不能为负");
            requireNonNeg(p.completedQuotaMaterial(), "完工定额材料");
            requireNonNeg(p.wipQuotaMaterial(), "在产品定额材料");
            requireNonNeg(p.completedQuotaHours(), "完工定额工时");
            requireNonNeg(p.wipQuotaHours(), "在产品定额工时");
            totalBase = totalBase.add(p.allocationBase());
        }
        if (!c.totalOverhead().isZero() && totalBase.signum() == 0)
            throw new IllegalArgumentException("存在待分配制造费用但分配标准合计为零，无法分配");
    }

    private static void requireNonNeg(BigDecimal v, String field) {
        if (v == null || v.signum() < 0) throw new IllegalArgumentException(field + "不能为负");
    }

    private static void requireRate(BigDecimal v, String field) {
        if (v == null || v.signum() < 0 || v.compareTo(BigDecimal.ONE) > 0)
            throw new IllegalArgumentException(field + "须在 0..1 之间");
    }
}
