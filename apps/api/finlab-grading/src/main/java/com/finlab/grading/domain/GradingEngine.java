package com.finlab.grading.domain;

import com.finlab.common.BusinessException;
import com.finlab.common.Money;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 自动判分引擎（纯领域逻辑，不依赖 Spring/DB，可单测）。
 * 判分口径="结果比对"：逐条标准答案与学生账套该科目的期末余额比对，按考点权重计分，定位错误。
 * 只读账（取自科目余额表），绝不改账——契约见 {@link com.finlab.grading.GradingService}。
 * 红线：分数用 BigDecimal 计算，杜绝 float/double。
 */
public final class GradingEngine {

    /**
     * @param standard 标准答案（按科目期末余额），不可为空
     * @param actuals  学生账套实际期末余额，key=科目代码
     */
    public GradingResult grade(List<StandardLine> standard, Map<String, ActualBalance> actuals) {
        if (standard == null || standard.isEmpty()) {
            throw new BusinessException("STANDARD_NOT_SET", "该任务尚未设置标准答案，无法判分");
        }
        List<LineOutcome> lines = new ArrayList<>(standard.size());
        int totalWeight = 0;
        int earnedWeight = 0;

        for (StandardLine s : standard) {
            totalWeight += s.weight();
            ActualBalance a = actuals.get(s.accountCode());
            Money actual = a == null ? null : a.closing();

            LineStatus status;
            int earned;
            String message;

            if (actual == null || actual.isZero()) {
                // 科目无余额：学生漏做或科目没动
                status = LineStatus.MISSING;
                earned = 0;
                message = "未填列：应为" + zh(s.direction()) + s.expectedClosing();
            } else if (actual.equalsAmount(s.expectedClosing())) {
                // 方向与金额都对
                status = LineStatus.CORRECT;
                earned = s.weight();
                message = "正确";
            } else if (actual.negate().equalsAmount(s.expectedClosing())) {
                // 金额相等但符号相反——余额做在了相反方向
                status = LineStatus.WRONG_DIRECTION;
                earned = 0;
                message = "方向相反：应在" + zh(s.direction()) + "方";
            } else {
                // 方向对、金额错
                status = LineStatus.WRONG_AMOUNT;
                earned = 0;
                message = "金额错误：应为" + s.expectedClosing() + "，实为" + actual;
            }

            earnedWeight += earned;
            lines.add(new LineOutcome(s.accountCode(), s.accountName(), s.direction(),
                    s.expectedClosing(), actual, status, earned, s.weight(), message));
        }

        int score = totalWeight == 0 ? 0
                : BigDecimal.valueOf(earnedWeight).multiply(BigDecimal.valueOf(100))
                    .divide(BigDecimal.valueOf(totalWeight), 0, RoundingMode.HALF_UP).intValue();

        return new GradingResult(score, totalWeight, earnedWeight, lines);
    }

    private static String zh(com.finlab.common.DebitCredit d) {
        return d == com.finlab.common.DebitCredit.DEBIT ? "借" : "贷";
    }
}
