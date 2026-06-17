package com.finlab.tax.domain;

import com.finlab.common.Money;

import java.math.BigDecimal;
import java.util.List;

/**
 * S7a 增值税计税（白盒，纯 Java，不依赖 Spring/DB）。
 *
 * <p>同一引擎双用：既算教师标准答案、又算判分基准（{@link VatFilingGrading}），零口径漂移。
 * 红线：涉税/计税确定性、可逐行审、AI 不参与；金额一律 {@link Money}(BigDecimal, 2 位 HALF_UP)。
 *
 * <p>两套口径：
 * <ul>
 *   <li><b>一般纳税人 GENERAL</b>：销项税额 = Σ(不含税销售额 × 税率，逐行 2 位 HALF_UP)；
 *       进项税额 = Σ可抵扣进项；本期应纳税额 = max(0, 销项 − 进项 − 上期留抵)；
 *       期末留抵 = max(0, 进项 + 上期留抵 − 销项)。两者至多一个为正。</li>
 *   <li><b>小规模 SMALL_SCALE</b>：简易征收，应纳税额 = Σ(不含税销售额 × 征收率)，不抵扣进项、无留抵。</li>
 * </ul>
 */
public final class VatCalculation {
    private VatCalculation() {}

    public enum TaxpayerType {
        GENERAL, SMALL_SCALE;
        public static TaxpayerType of(String v) {
            if (v == null || v.isBlank()) return GENERAL;
            return TaxpayerType.valueOf(v);
        }
    }

    /** 销项明细：不含税销售额 × 税率(一般)/征收率(小规模)。 */
    public record SalesLine(Money exclAmount, BigDecimal rate) {}

    /** 进项明细：可抵扣进项税额（仅一般纳税人）。 */
    public record InputLine(Money deductibleVat) {}

    /** 计税输入：纳税人类型 + 销项明细 + 进项明细 + 上期留抵税额。 */
    public record VatCase(TaxpayerType taxpayerType, List<SalesLine> sales,
                          List<InputLine> inputs, Money priorCredit) {}

    /**
     * 计税结果：销项税额 / 进项税额 / 上期留抵 / 本期应纳税额 / 期末留抵 / 不含税销售额合计。
     * 小规模：outputVat=inputVat=priorCredit=endingCredit=0，taxPayable=销售额×征收率。
     */
    public record VatResult(Money outputVat, Money inputVat, Money priorCredit,
                            Money taxPayable, Money endingCredit, Money salesTotal) {}

    public static VatResult compute(VatCase c) {
        if (c == null) throw new IllegalArgumentException("增值税计税输入不能为空");
        TaxpayerType type = c.taxpayerType() == null ? TaxpayerType.GENERAL : c.taxpayerType();
        List<SalesLine> sales = c.sales() == null ? List.of() : c.sales();

        Money salesTotal = Money.ZERO;
        Money outputVat = Money.ZERO;   // 一般=销项税额；小规模=应纳税额（按征收率算）
        for (SalesLine s : sales) {
            if (s.exclAmount() == null || s.rate() == null)
                throw new IllegalArgumentException("销项明细的不含税销售额与税率不能为空");
            if (s.exclAmount().isNegative() || s.rate().signum() < 0)
                throw new IllegalArgumentException("销项明细的不含税销售额与税率不能为负");
            salesTotal = salesTotal.add(s.exclAmount());
            // 逐行计税后舍入到分（贴合每张发票单独计税口径）
            outputVat = outputVat.add(new Money(s.exclAmount().value().multiply(s.rate())));
        }

        if (type == TaxpayerType.SMALL_SCALE) {
            // 简易征收：不抵扣进项、无留抵；应纳税额 = 销售额 × 征收率（即上面逐行累加值）
            return new VatResult(Money.ZERO, Money.ZERO, Money.ZERO, outputVat, Money.ZERO, salesTotal);
        }

        // 一般纳税人
        Money inputVat = Money.ZERO;
        List<InputLine> inputs = c.inputs() == null ? List.of() : c.inputs();
        for (InputLine in : inputs) {
            if (in.deductibleVat() == null) throw new IllegalArgumentException("进项税额不能为空");
            if (in.deductibleVat().isNegative()) throw new IllegalArgumentException("进项税额不能为负");
            inputVat = inputVat.add(in.deductibleVat());
        }
        Money priorCredit = c.priorCredit() == null ? Money.ZERO : c.priorCredit();
        if (priorCredit.isNegative()) throw new IllegalArgumentException("上期留抵税额不能为负");

        // net = 销项 − 进项 − 上期留抵；net>0 为应纳税额，net<0 取绝对值为期末留抵
        Money net = outputVat.subtract(inputVat).subtract(priorCredit);
        Money taxPayable = net.isNegative() ? Money.ZERO : net;
        Money endingCredit = net.isNegative() ? net.negate() : Money.ZERO;
        return new VatResult(outputVat, inputVat, priorCredit, taxPayable, endingCredit, salesTotal);
    }
}
