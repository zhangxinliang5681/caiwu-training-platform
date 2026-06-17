package com.finlab.tax.domain;

import com.finlab.common.Money;
import com.finlab.tax.domain.VatCalculation.InputLine;
import com.finlab.tax.domain.VatCalculation.SalesLine;
import com.finlab.tax.domain.VatCalculation.TaxpayerType;
import com.finlab.tax.domain.VatCalculation.VatCase;
import com.finlab.tax.domain.VatCalculation.VatResult;
import com.finlab.tax.domain.VatFilingGrading.GradeResult;
import com.finlab.tax.domain.VatFilingGrading.LineResult;
import com.finlab.tax.domain.VatFilingGrading.StandardLine;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** S7a 增值税申报判分白盒单测：逐环节加权、全对 100、隔离连环错、MISSING。 */
class VatFilingGradingTest {

    private static SalesLine sale(String excl, String rate) {
        return new SalesLine(Money.of(excl), new BigDecimal(rate));
    }

    /** 一般纳税人标准结果：销项 17500 / 进项 10000 / 应纳 6000 / 留抵 0。 */
    private static VatResult generalResult() {
        return VatCalculation.compute(new VatCase(TaxpayerType.GENERAL,
                List.of(sale("100000", "0.13"), sale("50000", "0.09")),
                List.of(new InputLine(Money.of("8000")), new InputLine(Money.of("2000"))),
                Money.of("1500")));
    }

    private static LineResult line(GradeResult g, String key) {
        return g.lines().stream().filter(l -> l.key().equals(key)).findFirst().orElseThrow();
    }

    @Test
    void expectedAnswers_generalHasFourSteps() {
        Map<String, BigDecimal> exp = VatFilingGrading.expectedAnswers(generalResult(), TaxpayerType.GENERAL);
        assertEquals(List.of("OUTPUT_VAT", "INPUT_VAT", "TAX_PAYABLE", "ENDING_CREDIT"),
                List.copyOf(exp.keySet()));
        assertEquals(0, exp.get("TAX_PAYABLE").compareTo(new BigDecimal("6000")));
    }

    @Test
    void allCorrect_scores100() {
        List<StandardLine> std = VatFilingGrading.defaultStandard(generalResult(), TaxpayerType.GENERAL);
        Map<String, BigDecimal> ans = Map.of(
                "OUTPUT_VAT", new BigDecimal("17500"),
                "INPUT_VAT", new BigDecimal("10000"),
                "TAX_PAYABLE", new BigDecimal("6000"),
                "ENDING_CREDIT", new BigDecimal("0"));
        GradeResult g = VatFilingGrading.grade(std, ans);
        assertEquals(0, g.score().compareTo(new BigDecimal("100")));
        assertEquals(4, g.earnedWeight());
        assertEquals(4, g.totalWeight());
    }

    @Test
    void isolatesChainedErrors() {
        // 学生算错销项(17000)→应纳也跟着错(7000)，但进项(10000)、留抵(0)算对仍各得分
        List<StandardLine> std = VatFilingGrading.defaultStandard(generalResult(), TaxpayerType.GENERAL);
        Map<String, BigDecimal> ans = Map.of(
                "OUTPUT_VAT", new BigDecimal("17000"),   // 错
                "INPUT_VAT", new BigDecimal("10000"),    // 对
                "TAX_PAYABLE", new BigDecimal("7000"),   // 因销项错而错
                "ENDING_CREDIT", new BigDecimal("0"));   // 对
        GradeResult g = VatFilingGrading.grade(std, ans);
        assertEquals("WRONG", line(g, "OUTPUT_VAT").status());
        assertEquals("CORRECT", line(g, "INPUT_VAT").status());   // 隔离连环错：上一步错不连坐
        assertEquals("WRONG", line(g, "TAX_PAYABLE").status());
        assertEquals("CORRECT", line(g, "ENDING_CREDIT").status());
        assertEquals(2, g.earnedWeight());
        assertEquals(0, g.score().compareTo(new BigDecimal("50.00")));
    }

    @Test
    void missingAnswerMarkedMissing_smallScale() {
        VatResult r = VatCalculation.compute(new VatCase(TaxpayerType.SMALL_SCALE,
                List.of(sale("100000", "0.03")), List.of(), Money.ZERO));  // 应纳 3000
        List<StandardLine> std = VatFilingGrading.defaultStandard(r, TaxpayerType.SMALL_SCALE);
        Map<String, BigDecimal> ans = new HashMap<>();
        ans.put("TAX_PAYABLE", new BigDecimal("3000"));   // 只答应纳，漏答销售额合计
        GradeResult g = VatFilingGrading.grade(std, ans);
        assertEquals("MISSING", line(g, "SALES_TOTAL").status());
        assertEquals("CORRECT", line(g, "TAX_PAYABLE").status());
        assertEquals(1, g.earnedWeight());
        assertEquals(2, g.totalWeight());
    }
}
