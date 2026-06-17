package com.finlab.tax.domain;

import com.finlab.tax.domain.CitCalculation.CitResult;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * S7c 企业所得税申报确定性判分（白盒）：逐环节加权比对 + <b>隔离连环错</b>。
 *
 * <p>红线：涉税/计税判分确定性、可逐行审，AI 不参与计分（诊断留后续子切片）。
 *
 * <p><b>隔离连环错</b>：每个环节标准值由 {@link CitCalculation} 从<em>标准上游</em>算出，
 * 学生每环节单独比对——上一步算错不连累下一步给分。比对用 {@link BigDecimal#compareTo}（忽略小数位）。
 *
 * <p>判分键：{@code TAXABLE_INCOME} 应纳税所得额、{@code TAX_PAYABLE} 应纳所得税额。
 */
public final class CitGrading {
    private CitGrading() {}

    public record StandardLine(String key, BigDecimal expected, int weight) {}

    /** status：CORRECT / WRONG / MISSING。 */
    public record LineResult(String key, int weight, int earned, String status) {}

    public record GradeResult(BigDecimal score, int earnedWeight, int totalWeight, List<LineResult> lines) {}

    /** 标准答案逐环节展开为 键→标准值。 */
    public static Map<String, BigDecimal> expectedAnswers(CitResult r) {
        Map<String, BigDecimal> m = new LinkedHashMap<>();
        m.put("TAXABLE_INCOME", r.taxableIncome().value());
        m.put("TAX_PAYABLE", r.taxPayable().value());
        return m;
    }

    /** 默认评分标准：每个环节等权（weight=1）。 */
    public static List<StandardLine> defaultStandard(CitResult r) {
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
