package com.finlab.tax.domain;

import com.finlab.tax.domain.IitCalculation.IitResult;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * S7d 个人所得税申报确定性判分（白盒）：逐环节加权比对 + <b>隔离连环错</b>。
 *
 * <p>红线：涉税/计税判分确定性、可逐行审，AI 不参与计分。每环节标准值由 {@link IitCalculation} 从标准上游算出，
 * 学生每环节单独比对（{@link BigDecimal#compareTo} 忽略小数位），上一步错不连累下一步。
 *
 * <p>判分键：{@code TAXABLE_INCOME} 应纳税所得额、{@code TAX_PAYABLE} 应纳税额。
 */
public final class IitGrading {
    private IitGrading() {}

    public record StandardLine(String key, BigDecimal expected, int weight) {}

    /** status：CORRECT / WRONG / MISSING。 */
    public record LineResult(String key, int weight, int earned, String status) {}

    public record GradeResult(BigDecimal score, int earnedWeight, int totalWeight, List<LineResult> lines) {}

    public static Map<String, BigDecimal> expectedAnswers(IitResult r) {
        Map<String, BigDecimal> m = new LinkedHashMap<>();
        m.put("TAXABLE_INCOME", r.taxableIncome().value());
        m.put("TAX_PAYABLE", r.taxPayable().value());
        return m;
    }

    public static List<StandardLine> defaultStandard(IitResult r) {
        List<StandardLine> lines = new ArrayList<>();
        expectedAnswers(r).forEach((k, v) -> lines.add(new StandardLine(k, v, 1)));
        return lines;
    }

    public static GradeResult grade(List<StandardLine> std, Map<String, BigDecimal> answer) {
        List<LineResult> lines = new ArrayList<>();
        int total = 0, earned = 0;
        for (StandardLine sl : std) {
            total += sl.weight();
            BigDecimal a = answer == null ? null : answer.get(sl.key());
            if (a == null) {
                lines.add(new LineResult(sl.key(), sl.weight(), 0, "MISSING"));
            } else if (a.compareTo(sl.expected()) == 0) {
                earned += sl.weight();
                lines.add(new LineResult(sl.key(), sl.weight(), sl.weight(), "CORRECT"));
            } else {
                lines.add(new LineResult(sl.key(), sl.weight(), 0, "WRONG"));
            }
        }
        BigDecimal score = total == 0 ? BigDecimal.ZERO
                : BigDecimal.valueOf(earned).multiply(BigDecimal.valueOf(100))
                        .divide(BigDecimal.valueOf(total), 2, RoundingMode.HALF_UP);
        return new GradeResult(score, earned, total, lines);
    }
}
