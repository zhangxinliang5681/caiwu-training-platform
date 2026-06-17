package com.finlab.tax.domain;

import com.finlab.common.Money;
import com.finlab.tax.domain.CitCalculation.CitCase;
import com.finlab.tax.domain.CitCalculation.CitResult;
import com.finlab.tax.domain.CitGrading.GradeResult;
import com.finlab.tax.domain.CitGrading.LineResult;
import com.finlab.tax.domain.CitGrading.StandardLine;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** S7c 企业所得税判分白盒单测：全对 100、隔离连环错、MISSING。 */
class CitGradingTest {

    private static CitResult anchor() {
        return CitCalculation.compute(new CitCase(
                Money.of("800000"), Money.of("50000"), Money.of("30000"), null));  // 820000 / 205000
    }

    private static LineResult line(GradeResult g, String key) {
        return g.lines().stream().filter(l -> l.key().equals(key)).findFirst().orElseThrow();
    }

    @Test
    void allCorrect_scores100() {
        List<StandardLine> std = CitGrading.defaultStandard(anchor());
        GradeResult g = CitGrading.grade(std, Map.of(
                "TAXABLE_INCOME", new BigDecimal("820000"),
                "TAX_PAYABLE", new BigDecimal("205000")));
        assertEquals(0, g.score().compareTo(new BigDecimal("100")));
        assertEquals(2, g.earnedWeight());
    }

    @Test
    void isolatesChainedError() {
        // 应纳税所得额算错(800000) → 应纳税额随之错(200000)；但每环节独立比对，应纳税所得额错只丢自己那项
        List<StandardLine> std = CitGrading.defaultStandard(anchor());
        GradeResult g = CitGrading.grade(std, Map.of(
                "TAXABLE_INCOME", new BigDecimal("800000"),   // 错
                "TAX_PAYABLE", new BigDecimal("205000")));    // 对（照标准上游）
        assertEquals("WRONG", line(g, "TAXABLE_INCOME").status());
        assertEquals("CORRECT", line(g, "TAX_PAYABLE").status());
        assertEquals(1, g.earnedWeight());
        assertEquals(0, g.score().compareTo(new BigDecimal("50.00")));
    }

    @Test
    void missingMarkedMissing() {
        List<StandardLine> std = CitGrading.defaultStandard(anchor());
        GradeResult g = CitGrading.grade(std, Map.of("TAX_PAYABLE", new BigDecimal("205000")));
        assertEquals("MISSING", line(g, "TAXABLE_INCOME").status());
        assertEquals(1, g.earnedWeight());
        assertEquals(2, g.totalWeight());
    }
}
