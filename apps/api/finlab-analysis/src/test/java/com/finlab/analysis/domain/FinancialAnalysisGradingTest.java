package com.finlab.analysis.domain;

import com.finlab.analysis.domain.FinancialRatio.AnalysisResult;
import com.finlab.analysis.domain.FinancialRatio.FinancialData;
import com.finlab.analysis.domain.FinancialAnalysisGrading.GradeResult;
import com.finlab.analysis.domain.FinancialAnalysisGrading.StandardLine;
import com.finlab.common.Money;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** S8a 财务分析判分白盒单测：全对满分 / 隔离连环错 / 漏填 MISSING。 */
class FinancialAnalysisGradingTest {

    private static AnalysisResult anchor() {
        return FinancialRatio.compute(new FinancialData(
                Money.of("600000"), Money.of("200000"), Money.of("150000"), Money.of("1000000"),
                Money.of("300000"), Money.of("400000"), Money.of("600000"),
                Money.of("800000"), Money.of("500000"), Money.of("120000")));
    }

    @Test
    void 全对满分() {
        List<StandardLine> std = FinancialAnalysisGrading.defaultStandard(anchor());
        Map<String, BigDecimal> perfect = new HashMap<>(anchor().expectedAnswers());
        GradeResult g = FinancialAnalysisGrading.grade(std, perfect);
        assertEquals(0, g.score().compareTo(new BigDecimal("100.00")));
        assertEquals(11, g.totalWeight());
        assertEquals(11, g.earnedWeight());
        assertTrue(g.lines().stream().allMatch(l -> l.status().equals("CORRECT")));
    }

    @Test
    void 隔离连环错_一比率错不连累其余() {
        List<StandardLine> std = FinancialAnalysisGrading.defaultStandard(anchor());
        Map<String, BigDecimal> ans = new HashMap<>(anchor().expectedAnswers());
        ans.put(FinancialRatio.CURRENT_RATIO, new BigDecimal("9.99")); // 故意错
        GradeResult g = FinancialAnalysisGrading.grade(std, ans);
        // 11 个比率，错 1 个 → 10/11×100 = 90.91
        assertEquals(0, g.score().compareTo(new BigDecimal("90.91")));
        assertTrue(g.lines().stream().anyMatch(l -> l.key().equals(FinancialRatio.CURRENT_RATIO) && l.status().equals("WRONG")));
        assertTrue(g.lines().stream().filter(l -> !l.key().equals(FinancialRatio.CURRENT_RATIO))
                .allMatch(l -> l.status().equals("CORRECT")));
    }

    @Test
    void 漏填记MISSING不得分() {
        List<StandardLine> std = FinancialAnalysisGrading.defaultStandard(anchor());
        Map<String, BigDecimal> ans = new HashMap<>(anchor().expectedAnswers());
        ans.remove(FinancialRatio.QUICK_RATIO);
        GradeResult g = FinancialAnalysisGrading.grade(std, ans);
        assertEquals(10, g.earnedWeight());
        assertTrue(g.lines().stream().anyMatch(l -> l.key().equals(FinancialRatio.QUICK_RATIO) && l.status().equals("MISSING")));
    }

    @Test
    void 比对忽略小数位() {
        List<StandardLine> std = FinancialAnalysisGrading.defaultStandard(anchor());
        Map<String, BigDecimal> ans = new HashMap<>(anchor().expectedAnswers());
        ans.put(FinancialRatio.CURRENT_RATIO, new BigDecimal("2.000")); // 同值不同 scale
        ans.put(FinancialRatio.TOTAL_ASSET_TURNOVER, new BigDecimal("0.8")); // 0.8 == 0.80
        GradeResult g = FinancialAnalysisGrading.grade(std, ans);
        assertEquals(0, g.score().compareTo(new BigDecimal("100.00")));
    }
}
