package com.finlab.accounting.core.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * S6a 成本核算确定性判分（白盒）：逐环节加权比对 + <b>隔离连环错重算</b>。
 *
 * <p>红线：涉钱/分配/结转判分确定性、可逐行审，AI 不参与计分（诊断留后续子切片）。
 *
 * <p><b>隔离连环错</b>：每个环节的标准值（{@link #expectedAnswers}）都由 {@link CostAccounting} 从
 * <em>标准上游</em> 算出，学生每个环节单独与标准值比对——上一步算错不连累下一步给分。
 * 比对用 {@link BigDecimal#compareTo}（忽略小数位，"5" 与 "5.00" 视为相等），到分容差。
 *
 * <p>判分键：{@code OVERHEAD_RATE} 制造费用分配率；按产品 {@code OVERHEAD:名} 分得制造费用、
 * {@code FINISHED:名} 完工产品成本、{@code WIP:名} 月末在产品成本、{@code UNIT:名} 完工单位成本；
 * {@code CARRY} 完工产品成本结转合计。
 */
public final class CostAccountingGrading {
    private CostAccountingGrading() {}

    public record StandardLine(String key, BigDecimal expected, int weight) {}

    /** status：CORRECT / WRONG / MISSING。 */
    public record LineResult(String key, int weight, int earned, String status) {}

    public record GradeResult(BigDecimal score, int earnedWeight, int totalWeight, List<LineResult> lines) {}

    /** 标准答案逐环节展开为 键→标准值（顺序稳定，供判分/前端回显/教师复核）。 */
    public static Map<String, BigDecimal> expectedAnswers(CostAccounting.CostResult r) {
        Map<String, BigDecimal> m = new LinkedHashMap<>();
        m.put("OVERHEAD_RATE", r.overheadRate());
        for (CostAccounting.ProductCostResult p : r.products()) {
            m.put("OVERHEAD:" + p.name(), p.allocatedOverhead().value());
            m.put("FINISHED:" + p.name(), p.finishedTotal().value());
            m.put("WIP:" + p.name(), p.wipTotal().value());
            m.put("UNIT:" + p.name(), p.unitCost().value());
        }
        m.put("CARRY", r.carryForwardAmount().value());
        return m;
    }

    /** 默认评分标准：每个环节等权（weight=1），逐环节给分。服务层可按教学需要重配权重。 */
    public static List<StandardLine> defaultStandard(CostAccounting.CostResult r) {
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
