package com.finlab.tax.domain;

import com.finlab.common.Money;
import com.finlab.tax.domain.SurtaxCalculation.SurtaxCase;
import com.finlab.tax.domain.SurtaxCalculation.SurtaxResult;
import com.finlab.tax.domain.SurtaxGrading.GradeResult;
import com.finlab.tax.domain.SurtaxGrading.LineResult;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** S7e 附加税费判分白盒单测：全对 100、隔离连环错、MISSING。 */
class SurtaxGradingTest {

    private static SurtaxResult anchor() {
        return SurtaxCalculation.compute(new SurtaxCase(Money.of("8000"), null, null, null)); // 560/240/160/960
    }

    private static LineResult line(GradeResult g, String key) {
        return g.lines().stream().filter(l -> l.key().equals(key)).findFirst().orElseThrow();
    }

    @Test
    void allCorrect_scores100() {
        GradeResult g = SurtaxGrading.grade(SurtaxGrading.defaultStandard(anchor()), Map.of(
                "URBAN_MAINTENANCE_TAX", new BigDecimal("560"),
                "EDUCATION_SURCHARGE", new BigDecimal("240"),
                "LOCAL_EDUCATION_SURCHARGE", new BigDecimal("160"),
                "TOTAL_SURTAX", new BigDecimal("960")));
        assertEquals(0, g.score().compareTo(new BigDecimal("100")));
        assertEquals(4, g.earnedWeight());
    }

    @Test
    void isolatesChainedError() {
        // 城建税算错(500)、合计随之错(900)，但教育/地方教育对 → 4 环节得 2 = 50
        GradeResult g = SurtaxGrading.grade(SurtaxGrading.defaultStandard(anchor()), Map.of(
                "URBAN_MAINTENANCE_TAX", new BigDecimal("500"),  // 错
                "EDUCATION_SURCHARGE", new BigDecimal("240"),    // 对
                "LOCAL_EDUCATION_SURCHARGE", new BigDecimal("160"), // 对
                "TOTAL_SURTAX", new BigDecimal("900")));         // 错
        assertEquals("WRONG", line(g, "URBAN_MAINTENANCE_TAX").status());
        assertEquals("CORRECT", line(g, "EDUCATION_SURCHARGE").status());
        assertEquals("WRONG", line(g, "TOTAL_SURTAX").status());
        assertEquals(2, g.earnedWeight());
        assertEquals(0, g.score().compareTo(new BigDecimal("50.00")));
    }

    @Test
    void missingMarkedMissing() {
        Map<String, BigDecimal> ans = new HashMap<>();
        ans.put("TOTAL_SURTAX", new BigDecimal("960"));
        GradeResult g = SurtaxGrading.grade(SurtaxGrading.defaultStandard(anchor()), ans);
        assertEquals("MISSING", line(g, "URBAN_MAINTENANCE_TAX").status());
        assertEquals("CORRECT", line(g, "TOTAL_SURTAX").status());
        assertEquals(1, g.earnedWeight());
        assertEquals(4, g.totalWeight());
    }
}
