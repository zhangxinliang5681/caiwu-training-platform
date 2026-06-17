package com.finlab.tax.domain;

import com.finlab.common.Money;

/**
 * S7d 个人所得税计税（工资薪金所得，白盒，纯 Java，不依赖 Spring/DB）。
 *
 * <p>同一引擎双用：既算教师标准答案、又算判分基准（{@link IitGrading}），零口径漂移。
 * 红线：涉税/计税确定性、可逐行审、AI 不参与；金额一律 {@link Money}(BigDecimal, 2 位 HALF_UP)。
 *
 * <p>计税链（按月，手工录入轨）：
 * <pre>
 *   应纳税所得额 = max(0, 税前工资 − 减除费用(5000) − 专项扣除(三险一金) − 专项附加扣除 − 其他扣除)
 *   应纳税额     = max(0, 应纳税所得额 × 适用税率 − 速算扣除数)   （税率表见 {@link IitTaxBracket}）
 * </pre>
 * MVP 单月计算，不做累计预扣预缴跨期（留后续子切片）。
 */
public final class IitCalculation {
    private IitCalculation() {}

    /** 法定减除费用（起征点）5000 元/月。 */
    public static final Money STANDARD_THRESHOLD = Money.of("5000");

    /** 计税输入：税前工资 + 减除费用 + 专项扣除 + 专项附加扣除 + 其他扣除。 */
    public record IitCase(Money grossSalary, Money threshold, Money specialDeduction,
                          Money specialAdditionalDeduction, Money otherDeduction) {}

    /** 计税结果：税前工资 / 扣除合计 / 应纳税所得额 / 适用税率 / 速算扣除数 / 应纳税额。 */
    public record IitResult(Money grossSalary, Money totalDeduction, Money taxableIncome,
                            java.math.BigDecimal taxRate, Money quickDeduction, Money taxPayable) {}

    public static IitResult compute(IitCase c) {
        if (c == null) throw new IllegalArgumentException("个人所得税计税输入不能为空");
        Money gross = req(c.grossSalary(), "税前工资");
        Money threshold = c.threshold() == null ? STANDARD_THRESHOLD : c.threshold();
        Money special = nz(c.specialDeduction());
        Money specialAdd = nz(c.specialAdditionalDeduction());
        Money other = nz(c.otherDeduction());
        if (gross.isNegative() || threshold.isNegative() || special.isNegative()
                || specialAdd.isNegative() || other.isNegative())
            throw new IllegalArgumentException("工资及各项扣除不能为负");

        Money totalDeduction = threshold.add(special).add(specialAdd).add(other);
        Money taxable = gross.subtract(totalDeduction);
        if (taxable.isNegative()) taxable = Money.ZERO;

        IitTaxBracket bracket = IitTaxBracket.of(taxable.value());
        Money quick = new Money(bracket.quickDeduction());
        // 应纳税额 = 应纳税所得额 × 税率 − 速算扣除数，下限 0
        Money tax = new Money(taxable.value().multiply(bracket.rate())).subtract(quick);
        if (tax.isNegative()) tax = Money.ZERO;
        return new IitResult(gross, totalDeduction, taxable, bracket.rate(), quick, tax);
    }

    private static Money nz(Money m) { return m == null ? Money.ZERO : m; }
    private static Money req(Money m, String name) {
        if (m == null) throw new IllegalArgumentException(name + "不能为空");
        return m;
    }
}
