package com.finlab.tax.domain;

import com.finlab.common.Money;
import com.finlab.tax.domain.IitCalculation.IitCase;
import com.finlab.tax.domain.IitCalculation.IitResult;
import com.finlab.tax.domain.IitGrading.GradeResult;
import com.finlab.tax.domain.IitGrading.LineResult;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** S7d 个税判分白盒单测：全对 100、隔离连环错、MISSING。 */
class IitGradingTest {

    private static IitResult anchor() {
        return IitCalculation.compute(new IitCase(
                Money.of("30000"), null, Money.of("4500"), Money.of("2000"), Money.ZERO)); // 18500 / 2290
    }

    private static LineResult line(GradeResult g, String key) {
        return g.lines().stream().filter(l -> l.key().equals(key)).findFirst().orElseThrow();
    }

    @Test
    void allCorrect_scores100() {
        GradeResult g = IitGrading.grade(IitGrading.defaultStandard(anchor()), Map.of(
                "TAXABLE_INCOME", new BigDecimal("18500"),
                "TAX_PAYABLE", new BigDecimal("2290")));
        assertEquals(0, g.score().compareTo(new BigDecimal("100")));
        assertEquals(2, g.earnedWeight());
    }

    @Test
    void isolatesChainedError() {
        // 应纳税所得额错(18000)，应纳税额照标准上游对(2290) → 隔离连环错 = 50
        GradeResult g = IitGrading.grade(IitGrading.defaultStandard(anchor()), Map.of(
                "TAXABLE_INCOME", new BigDecimal("18000"),
                "TAX_PAYABLE", new BigDecimal("2290")));
        assertEquals("WRONG", line(g, "TAXABLE_INCOME").status());
        assertEquals("CORRECT", line(g, "TAX_PAYABLE").status());
        assertEquals(0, g.score().compareTo(new BigDecimal("50.00")));
    }

    @Test
    void missingMarkedMissing() {
        GradeResult g = IitGrading.grade(IitGrading.defaultStandard(anchor()), Map.of(
                "TAX_PAYABLE", new BigDecimal("2290")));
        assertEquals("MISSING", line(g, "TAXABLE_INCOME").status());
        assertEquals(1, g.earnedWeight());
        assertEquals(2, g.totalWeight());
    }
}
