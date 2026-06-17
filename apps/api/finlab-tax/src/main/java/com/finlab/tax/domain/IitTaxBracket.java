package com.finlab.tax.domain;

import java.math.BigDecimal;

/**
 * S7d 个人所得税——工资薪金所得按月七级超额累进税率表（含速算扣除数）。白盒、可单测。
 *
 * <p>口径：综合所得换算的<b>按月</b>税率表（全月应纳税所得额分级）。应纳税额 = 应纳税所得额 × 税率 − 速算扣除数。
 * upperInclusive = null 表示最高一级无上限。
 */
public enum IitTaxBracket {
    LEVEL_1(new BigDecimal("3000"),  "0.03", "0"),
    LEVEL_2(new BigDecimal("12000"), "0.10", "210"),
    LEVEL_3(new BigDecimal("25000"), "0.20", "1410"),
    LEVEL_4(new BigDecimal("35000"), "0.25", "2660"),
    LEVEL_5(new BigDecimal("55000"), "0.30", "4410"),
    LEVEL_6(new BigDecimal("80000"), "0.35", "7160"),
    LEVEL_7(null,                    "0.45", "15160");

    private final BigDecimal upperInclusive; // 该级全月应纳税所得额上限（含）；null=无上限
    private final BigDecimal rate;
    private final BigDecimal quickDeduction;

    IitTaxBracket(BigDecimal upperInclusive, String rate, String quickDeduction) {
        this.upperInclusive = upperInclusive;
        this.rate = new BigDecimal(rate);
        this.quickDeduction = new BigDecimal(quickDeduction);
    }

    public BigDecimal rate() { return rate; }
    public BigDecimal quickDeduction() { return quickDeduction; }

    /** 按全月应纳税所得额定位适用级次（超额累进：取第一个上限 ≥ 应纳税所得额的级次，最高级无上限兜底）。 */
    public static IitTaxBracket of(BigDecimal taxableIncome) {
        if (taxableIncome == null) throw new IllegalArgumentException("应纳税所得额不能为空");
        for (IitTaxBracket b : values())
            if (b.upperInclusive == null || taxableIncome.compareTo(b.upperInclusive) <= 0) return b;
        return LEVEL_7;
    }
}
