package com.finlab.tax.domain;

import com.finlab.common.Money;
import com.finlab.tax.domain.CitCalculation.CitCase;
import com.finlab.tax.domain.CitCalculation.CitResult;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

/** S7c 企业所得税计税白盒单测：调增调减→应纳税所得额→25% 应纳税额、亏损按 0、入参校验。 */
class CitCalculationTest {

    @Test
    void standard25Percent_withAdjustments() {
        // 利润 800000 + 调增 50000 − 调减 30000 = 820000 应纳税所得额；×25% = 205000
        CitResult r = CitCalculation.compute(new CitCase(
                Money.of("800000"), Money.of("50000"), Money.of("30000"), null));
        assertEquals(Money.of("820000"), r.taxableIncome());
        assertEquals(0, r.taxRate().compareTo(new BigDecimal("0.25")));
        assertEquals(Money.of("205000"), r.taxPayable());
    }

    @Test
    void lossFlooredAtZero() {
        // 利润 -50000 + 调增 20000 = -30000 → 应纳税所得额按 0、应纳税额 0
        CitResult r = CitCalculation.compute(new CitCase(
                Money.of("-50000"), Money.of("20000"), Money.ZERO, null));
        assertEquals(Money.ZERO, r.taxableIncome());
        assertEquals(Money.ZERO, r.taxPayable());
    }

    @Test
    void customRate_roundsToCent() {
        // 应纳税所得额 333333 × 15%(优惠率示意) = 49999.95
        CitResult r = CitCalculation.compute(new CitCase(
                Money.of("333333"), Money.ZERO, Money.ZERO, new BigDecimal("0.15")));
        assertEquals(Money.of("333333"), r.taxableIncome());
        assertEquals(Money.of("49999.95"), r.taxPayable());
    }

    @Test
    void rejectsInvalidInputs() {
        assertThrows(IllegalArgumentException.class, () -> CitCalculation.compute(null));
        assertThrows(IllegalArgumentException.class, () -> CitCalculation.compute(new CitCase(
                Money.of("100000"), Money.of("-1"), Money.ZERO, null)));
        assertThrows(IllegalArgumentException.class, () -> CitCalculation.compute(new CitCase(
                Money.of("100000"), Money.ZERO, Money.ZERO, new BigDecimal("1.5"))));
    }
}
