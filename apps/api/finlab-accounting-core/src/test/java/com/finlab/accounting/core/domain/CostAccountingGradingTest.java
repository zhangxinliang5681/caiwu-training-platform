package com.finlab.accounting.core.domain;

import com.finlab.common.Money;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** S6a 成本核算确定性判分：逐环节加权比对 + 隔离连环错重算。 */
class CostAccountingGradingTest {

    /** 复用 CostAccountingTest 的锚定算例算出标准答案。 */
    private CostAccounting.CostResult standardResult() {
        var jia = new CostAccounting.CostProduct("甲",
                new BigDecimal("800"), new BigDecimal("400"),
                new BigDecimal("1.0"), new BigDecimal("0.5"),
                Money.of("60000"), Money.of("18000"), new BigDecimal("6000"));
        var yi = new CostAccounting.CostProduct("乙",
                new BigDecimal("580"), BigDecimal.ZERO,
                new BigDecimal("1.0"), new BigDecimal("0"),
                Money.of("30000"), Money.of("12000"), new BigDecimal("4000"));
        return CostAccounting.compute(new CostAccounting.CostCase(List.of(jia, yi), Money.of("40000")));
    }

    @Test
    void 全对满分100() {
        var r = standardResult();
        var std = CostAccountingGrading.defaultStandard(r);
        var answer = CostAccountingGrading.expectedAnswers(r);

        var g = CostAccountingGrading.grade(std, answer);

        assertEquals(0, g.score().compareTo(new BigDecimal("100.00")));
        assertEquals(g.totalWeight(), g.earnedWeight());
        assertTrue(g.lines().stream().allMatch(l -> l.status().equals("CORRECT")));
    }

    @Test
    void 隔离连环错_分配率错不连累下游() {
        var r = standardResult();
        var std = CostAccountingGrading.defaultStandard(r);
        // 学生把分配率算错，但下游各项填的是（按标准上游算出的）正确值
        Map<String, BigDecimal> answer = new HashMap<>(CostAccountingGrading.expectedAnswers(r));
        answer.put("OVERHEAD_RATE", new BigDecimal("3.5")); // 错

        var g = CostAccountingGrading.grade(std, answer);

        // 10 个环节仅分配率 1 项错 → 90 分；下游 FINISHED/WIP/UNIT/CARRY 全因隔离重算照常得分
        assertEquals(0, g.score().compareTo(new BigDecimal("90.00")));
        assertTrue(g.lines().stream().anyMatch(l -> l.key().equals("OVERHEAD_RATE") && l.status().equals("WRONG")));
        assertTrue(g.lines().stream().anyMatch(l -> l.key().equals("FINISHED:甲") && l.status().equals("CORRECT")));
        assertTrue(g.lines().stream().anyMatch(l -> l.key().equals("CARRY") && l.status().equals("CORRECT")));
    }

    @Test
    void 缺项判为MISSING不得分() {
        var r = standardResult();
        var std = CostAccountingGrading.defaultStandard(r);
        Map<String, BigDecimal> answer = new HashMap<>(CostAccountingGrading.expectedAnswers(r));
        answer.remove("WIP:甲");

        var g = CostAccountingGrading.grade(std, answer);

        assertEquals(0, g.score().compareTo(new BigDecimal("90.00")));
        assertTrue(g.lines().stream().anyMatch(l -> l.key().equals("WIP:甲") && l.status().equals("MISSING")));
    }

    @Test
    void 数值相等忽略小数位() {
        var r = standardResult();
        var std = CostAccountingGrading.defaultStandard(r);
        Map<String, BigDecimal> answer = new HashMap<>(CostAccountingGrading.expectedAnswers(r));
        answer.put("UNIT:乙", new BigDecimal("100.0000")); // 标准 100，scale 不同仍算对

        var g = CostAccountingGrading.grade(std, answer);
        assertEquals(0, g.score().compareTo(new BigDecimal("100.00")));
    }
}
