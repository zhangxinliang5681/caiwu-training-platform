package com.finlab.analysis.domain;

import com.finlab.analysis.domain.FinancialRatio.AnalysisResult;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * S8a 财务分析确定性判分（白盒）：逐比率加权比对 + <b>隔离连环错</b>。
 *
 * <p>红线：判分确定性、可逐行审，AI 不参与计分（文字解读/诊断留后续）。
 *
 * <p><b>隔离连环错</b>：每个比率标准值由 {@link FinancialRatio} 从<em>标准报表数据</em>算出，
 * 学生每比率单独比对——某比率算错不连累其他比率给分。比对用 {@link BigDecimal#compareTo}（忽略小数位）。
 *
 * <p>判分键 = 比率键（CURRENT_RATIO / QUICK_RATIO / ... 见 {@link FinancialRatio}）。
 */
public final class FinancialAnalysisGrading {
    private FinancialAnalysisGrading() {}

    public record StandardLine(String key, BigDecimal expected, int weight) {}

    /** status：CORRECT / WRONG / MISSING。 */
    public record LineResult(String key, int weight, int earned, String status) {}

    public record GradeResult(BigDecimal score, int earnedWeight, int totalWeight, List<LineResult> lines) {}

    /** 默认评分标准：每个可算比率等权（weight=1）。 */
    public static List<StandardLine> defaultStandard(AnalysisResult r) {
        List<StandardLine> lines = new ArrayList<>();
        r.expectedAnswers().forEach((k, v) -> lines.add(new StandardLine(k, v, 1)));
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
