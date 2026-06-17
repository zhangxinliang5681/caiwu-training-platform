package com.finlab.tax.domain;

import com.finlab.common.Money;

import java.math.BigDecimal;

/**
 * S7c 企业所得税计税（白盒，纯 Java，不依赖 Spring/DB）。
 *
 * <p>同一引擎双用：既算教师标准答案、又算判分基准（{@link CitGrading}），零口径漂移。
 * 红线：涉税/计税确定性、可逐行审、AI 不参与；金额一律 {@link Money}(BigDecimal, 2 位 HALF_UP)。
 *
 * <p>计税链（手工录入轨，账上取数留后续）：
 * <pre>
 *   应纳税所得额 = max(0, 利润总额 + 纳税调整增加额 − 纳税调整减少额)
 *   应纳所得税额 = 应纳税所得额 × 税率（默认 25%）
 * </pre>
 * 利润总额可为负（亏损）；MVP 不做亏损弥补结转、不做小型微利分段优惠（留后续子切片）。
 */
public final class CitCalculation {
    private CitCalculation() {}

    /** 法定基本税率 25%。 */
    public static final BigDecimal STANDARD_RATE = new BigDecimal("0.25");

    /** 计税输入：利润总额 + 纳税调整增加/减少 + 税率。 */
    public record CitCase(Money profitTotal, Money adjustIncrease, Money adjustDecrease, BigDecimal taxRate) {}

    /** 计税结果：利润总额 / 调增 / 调减 / 应纳税所得额 / 税率 / 应纳所得税额。 */
    public record CitResult(Money profitTotal, Money adjustIncrease, Money adjustDecrease,
                            Money taxableIncome, BigDecimal taxRate, Money taxPayable) {}

    public static CitResult compute(CitCase c) {
        if (c == null) throw new IllegalArgumentException("企业所得税计税输入不能为空");
        Money profit = c.profitTotal() == null ? Money.ZERO : c.profitTotal();
        Money inc = c.adjustIncrease() == null ? Money.ZERO : c.adjustIncrease();
        Money dec = c.adjustDecrease() == null ? Money.ZERO : c.adjustDecrease();
        if (inc.isNegative() || dec.isNegative())
            throw new IllegalArgumentException("纳税调整增加/减少额不能为负");
        BigDecimal rate = c.taxRate() == null ? STANDARD_RATE : c.taxRate();
        if (rate.signum() < 0 || rate.compareTo(BigDecimal.ONE) > 0)
            throw new IllegalArgumentException("企业所得税税率应在 0~1 之间");

        // 应纳税所得额 = 利润总额 + 调增 − 调减，亏损（负）按 0 计税（不做亏损结转）
        Money taxable = profit.add(inc).subtract(dec);
        if (taxable.isNegative()) taxable = Money.ZERO;
        Money taxPayable = new Money(taxable.value().multiply(rate));
        return new CitResult(profit, inc, dec, taxable, rate, taxPayable);
    }
}
