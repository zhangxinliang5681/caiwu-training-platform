package com.finlab.tax.domain;

import com.finlab.common.Money;
import com.finlab.tax.domain.IitCalculation.IitCase;
import com.finlab.tax.domain.IitCalculation.IitResult;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

/** S7d 个税计税白盒单测：扣除→应纳税所得额→超额累进×税率−速算扣除数；起征点以下为 0；入参校验。 */
class IitCalculationTest {

    @Test
    void salary30000_level3() {
        // 30000 − (5000+4500+2000)=11500 = 18500 应纳税所得额；LEVEL_3 ×20%−1410 = 2290
        IitResult r = IitCalculation.compute(new IitCase(
                Money.of("30000"), null, Money.of("4500"), Money.of("2000"), Money.ZERO));
        assertEquals(Money.of("11500"), r.totalDeduction());
        assertEquals(Money.of("18500"), r.taxableIncome());
        assertEquals(0, r.taxRate().compareTo(new BigDecimal("0.20")));
        assertEquals(Money.of("2290"), r.taxPayable());
    }

    @Test
    void belowThreshold_zeroTax() {
        // 4000 < 5000 起征点 → 应纳税所得额 0、税 0
        IitResult r = IitCalculation.compute(new IitCase(
                Money.of("4000"), null, Money.ZERO, Money.ZERO, Money.ZERO));
        assertEquals(Money.ZERO, r.taxableIncome());
        assertEquals(Money.ZERO, r.taxPayable());
    }

    @Test
    void level1_lowBracket() {
        // 8000 − 5000 = 3000 应纳税所得额 → LEVEL_1 ×3%−0 = 90
        IitResult r = IitCalculation.compute(new IitCase(
                Money.of("8000"), null, Money.ZERO, Money.ZERO, Money.ZERO));
        assertEquals(Money.of("3000"), r.taxableIncome());
        assertEquals(Money.of("90"), r.taxPayable());
    }

    @Test
    void rejectsNegative() {
        assertThrows(IllegalArgumentException.class, () -> IitCalculation.compute(null));
        assertThrows(IllegalArgumentException.class, () -> IitCalculation.compute(new IitCase(
                Money.of("-1"), null, Money.ZERO, Money.ZERO, Money.ZERO)));
        assertThrows(IllegalArgumentException.class, () -> IitCalculation.compute(new IitCase(
                Money.of("10000"), null, Money.of("-1"), Money.ZERO, Money.ZERO)));
    }
}
