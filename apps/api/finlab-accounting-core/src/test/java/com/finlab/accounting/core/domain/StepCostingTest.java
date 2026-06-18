package com.finlab.accounting.core.domain;

import com.finlab.common.Money;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** S6f 分步法（逐步结转法）白盒：多工序顺序结转半成品。 */
class StepCostingTest {

    private StepCosting.Step step(String n, String mat, String lab, String oh, String comp, String wip, String rate) {
        return new StepCosting.Step(n, Money.of(mat), Money.of(lab), Money.of(oh),
                new BigDecimal(comp), new BigDecimal(wip), new BigDecimal(rate));
    }

    @Test
    void 逐步结转两步_无在产_末步出产成品() {
        // 车间一 32000 完工100→转出；车间二 转入32000+本步8000=40000 完工100→产成品
        var r = StepCosting.sequentialCarryForward(List.of(
                step("车间一", "20000", "8000", "4000", "100", "0", "1"),
                step("车间二", "0", "6000", "2000", "100", "0", "1")));

        assertEquals(0, r.steps().get(0).finishedCost().value().compareTo(new BigDecimal("32000")), "车间一转出半成品");
        assertEquals(0, r.steps().get(0).unitTransfer().value().compareTo(new BigDecimal("320")));
        assertEquals(0, r.steps().get(1).transferIn().value().compareTo(new BigDecimal("32000")), "车间二转入");
        assertEquals(0, r.finishedGoodsCost().value().compareTo(new BigDecimal("40000")), "产成品总成本");
        assertEquals(0, r.finishedUnitCost().value().compareTo(new BigDecimal("400")), "产成品单位成本");
    }

    @Test
    void 末步含在产_约当分层_守恒() {
        var r = StepCosting.sequentialCarryForward(List.of(
                step("车间一", "20000", "8000", "4000", "100", "0", "1"),   // 转出 32000
                step("车间二", "0", "6000", "2000", "80", "20", "0.5")));    // 转入32000+加工8000

        StepCosting.StepResult s2 = r.steps().get(1);
        // 转入+材料层 32000/约当100 → 完工25600；加工层 8000/约当90 → 完工7111.11；合计 32711.11
        assertEquals(0, s2.finishedCost().value().compareTo(new BigDecimal("32711.11")));
        // 守恒：完工 + 在产 = 成本池 40000
        assertEquals(0, s2.finishedCost().add(s2.wipCost()).value().compareTo(new BigDecimal("40000")));
    }

    @Test
    void 校验_负费用拒绝() {
        assertThrows(IllegalArgumentException.class, () -> StepCosting.sequentialCarryForward(
                List.of(step("X", "-1", "0", "0", "10", "0", "1"))));
    }

    // —— S6h 平行结转分步法（各步不结转半成品，平行汇总计入产成品份额）——
    private StepCosting.ParallelStep pstep(String n, String mat, String lab, String oh, String wMat, String wProc) {
        return new StepCosting.ParallelStep(n, Money.of(mat), Money.of(lab), Money.of(oh),
                new BigDecimal(wMat), new BigDecimal(wProc));
    }

    @Test
    void 平行结转_两步_平行汇总产成品_守恒() {
        // 产成品 100 件。
        // 车间一 材料30000 加工(8000+4000)=12000；广义在产品约当 材料20/加工10
        //   材料计入产成品 30000×100/120=25000；加工 12000×100/110=10909.09 → 份额35909.09
        // 车间二 材料0 加工(6000+3000)=9000；广义在产品约当 材料0/加工5
        //   加工 9000×100/105=8571.43 → 份额8571.43
        var r = StepCosting.parallelCarryForward(List.of(
                pstep("车间一", "30000", "8000", "4000", "20", "10"),
                pstep("车间二", "0", "6000", "3000", "0", "5")), new BigDecimal("100"));

        var s1 = r.steps().get(0);
        assertEquals(0, s1.toFinishedMaterial().value().compareTo(new BigDecimal("25000")), "车间一材料计入产成品");
        assertEquals(0, s1.toFinishedProcessing().value().compareTo(new BigDecimal("10909.09")), "车间一加工计入产成品");
        assertEquals(0, s1.toFinishedShare().value().compareTo(new BigDecimal("35909.09")), "车间一份额");
        // 守恒：本步费用 = 计入产成品 + 留存广义在产品
        assertEquals(0, s1.toFinishedShare().add(s1.broadWipCost()).value().compareTo(new BigDecimal("42000")));

        var s2 = r.steps().get(1);
        assertEquals(0, s2.toFinishedShare().value().compareTo(new BigDecimal("8571.43")), "车间二份额");

        assertEquals(0, r.finishedGoodsCost().value().compareTo(new BigDecimal("44480.52")), "平行汇总产成品总成本");
        assertEquals(0, r.finishedUnitCost().value().compareTo(new BigDecimal("444.81")), "产成品单位成本 44480.52/100");
    }

    @Test
    void 平行结转_无广义在产品_全计产成品() {
        var r = StepCosting.parallelCarryForward(List.of(
                pstep("车间一", "20000", "8000", "4000", "0", "0"),
                pstep("车间二", "0", "6000", "2000", "0", "0")), new BigDecimal("100"));
        assertEquals(0, r.finishedGoodsCost().value().compareTo(new BigDecimal("40000")), "无在产品则全部计入产成品");
        assertEquals(0, r.finishedUnitCost().value().compareTo(new BigDecimal("400")));
    }

    @Test
    void 平行结转_校验_负产量与负费用拒绝() {
        assertThrows(IllegalArgumentException.class, () -> StepCosting.parallelCarryForward(
                List.of(pstep("X", "100", "0", "0", "0", "0")), new BigDecimal("-1")));
        assertThrows(IllegalArgumentException.class, () -> StepCosting.parallelCarryForward(
                List.of(pstep("X", "-1", "0", "0", "0", "0")), new BigDecimal("100")));
    }
}
