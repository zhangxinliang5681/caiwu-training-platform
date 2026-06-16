package com.finlab.accounting.core.domain;

import com.finlab.common.Money;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/**
 * 银行对账确定性判分（S5a 白盒）：把学生对账结果与标准答案做结果比对 + 权重计分。
 * <p>红线：涉钱/平衡/分类的判分必须确定性、可逐行审；分数用 {@link BigDecimal} HALF_UP，不参与浮点。
 * AI 不参与本计分（仅在 S5b 做诊断/反馈，不改分数）。
 * <p>判分口径（沿用 S2 结果比对法）：
 * <ol>
 *   <li><b>调平</b>：调节表是否调平且调节后余额与标准一致；</li>
 *   <li><b>未达账项</b>：逐项比对（类别 + 金额）是否与标准一致，按权重得分。</li>
 * </ol>
 * 由于 {@link BankReconciliation#reconcile} 由学生录入的收付单/对账单确定性导出，
 * 比对学生结果 vs 标准结果即等价于比对其录入正确性。
 */
public final class ReconciliationGrading {
    private ReconciliationGrading() {}

    /** 标准未达账项：类别(OutstandingType 名) + 金额 + 权重。 */
    public record StandardOutstanding(String type, Money amount, int weight) {}

    /** 标准答案：期望调平 + 期望企业方调节后余额 + 调平权重 + 标准未达账项集合。 */
    public record Standard(boolean expectBalanced, Money expectedAdjusted, int balanceWeight,
                           List<StandardOutstanding> outstanding) {}

    /** 单项判分结果。status：CORRECT/MISSING/WRONG/EXTRA。 */
    public record LineResult(String key, int weight, int earned, String status, String message) {}

    /** 判分结果：分数 + 得分权重/总权重 + 逐项明细。 */
    public record GradeResult(BigDecimal score, int earnedWeight, int totalWeight, List<LineResult> lines) {}

    public static GradeResult grade(Standard std, BankReconciliationStatement stmt, ReconciliationResult actual) {
        List<LineResult> lines = new ArrayList<>();
        int total = 0, earned = 0;

        // ① 调平 + 调节后余额
        total += std.balanceWeight();
        boolean balOk = stmt.balanced() == std.expectBalanced()
                && (!std.expectBalanced() || stmt.companyAdjusted().equalsAmount(std.expectedAdjusted()));
        int balEarned = balOk ? std.balanceWeight() : 0;
        earned += balEarned;
        lines.add(new LineResult("BALANCE", std.balanceWeight(), balEarned,
                balOk ? "CORRECT" : "WRONG",
                balOk ? "调节表调平且调节后余额正确" : "调节表未平或调节后余额不符标准"));

        // ② 未达账项逐项比对（类别 + 金额，多重集消耗匹配）
        List<OutstandingItem> pool = new ArrayList<>(actual.outstanding());
        for (StandardOutstanding si : std.outstanding()) {
            total += si.weight();
            int idx = -1;
            for (int i = 0; i < pool.size(); i++) {
                OutstandingItem oi = pool.get(i);
                if (oi.type().name().equals(si.type()) && oi.amount().equalsAmount(si.amount())) { idx = i; break; }
            }
            if (idx >= 0) {
                pool.remove(idx);
                earned += si.weight();
                lines.add(new LineResult("OUT:" + si.type(), si.weight(), si.weight(), "CORRECT",
                        label(si.type()) + " " + si.amount() + " 已正确识别"));
            } else {
                lines.add(new LineResult("OUT:" + si.type(), si.weight(), 0, "MISSING",
                        label(si.type()) + " " + si.amount() + " 未识别或金额有误"));
            }
        }
        // 多识别的未达账项：提示不计分（本切片不倒扣）
        for (OutstandingItem extra : pool)
            lines.add(new LineResult("EXTRA", 0, 0, "EXTRA",
                    "多识别未达账项：" + label(extra.type().name()) + " " + extra.amount()));

        BigDecimal score = total == 0 ? BigDecimal.ZERO
                : BigDecimal.valueOf(earned).multiply(BigDecimal.valueOf(100))
                        .divide(BigDecimal.valueOf(total), 2, RoundingMode.HALF_UP);
        return new GradeResult(score, earned, total, lines);
    }

    private static String label(String type) {
        return switch (type) {
            case "COMPANY_RECEIVED_BANK_NOT" -> "企业已收银行未收";
            case "COMPANY_PAID_BANK_NOT" -> "企业已付银行未付";
            case "BANK_RECEIVED_COMPANY_NOT" -> "银行已收企业未收";
            case "BANK_PAID_COMPANY_NOT" -> "银行已付企业未付";
            default -> type;
        };
    }
}
