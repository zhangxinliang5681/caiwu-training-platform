package com.finlab.grading.domain;

import com.finlab.common.BusinessException;
import com.finlab.common.DebitCredit;
import com.finlab.common.Money;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** 判分引擎纯领域单测（白盒）：满分 / 部分分+错误定位 / 方向反 / 缺标准答案。 */
class GradingEngineTest {

    private final GradingEngine engine = new GradingEngine();

    private static StandardLine std(String code, String name, DebitCredit dir, String amt, int w) {
        return new StandardLine(code, name, dir, Money.of(amt), w);
    }

    @Test
    void 全对得满分() {
        var standard = List.of(
                std("1001", "库存现金", DebitCredit.DEBIT, "400", 50),
                std("6001", "主营业务收入", DebitCredit.CREDIT, "400", 50));
        var actuals = Map.of(
                "1001", new ActualBalance("1001", Money.of("400")),
                "6001", new ActualBalance("6001", Money.of("400")));

        GradingResult r = engine.grade(standard, actuals);

        assertEquals(100, r.score());
        assertEquals(100, r.totalWeight());
        assertEquals(100, r.earnedWeight());
        assertTrue(r.lines().stream().allMatch(l -> l.status() == LineStatus.CORRECT));
    }

    @Test
    void 漏做与金额错_部分得分且定位错误() {
        var standard = List.of(
                std("1001", "库存现金", DebitCredit.DEBIT, "400", 40),
                std("1122", "应收账款", DebitCredit.DEBIT, "600", 40),
                std("6001", "主营业务收入", DebitCredit.CREDIT, "1000", 20));
        var actuals = Map.of(
                "1001", new ActualBalance("1001", Money.of("400")),     // 对
                "1122", new ActualBalance("1122", Money.of("500")),     // 金额错
                "6001", new ActualBalance("6001", Money.ZERO));         // 漏做(零余额)

        GradingResult r = engine.grade(standard, actuals);

        assertEquals(40, r.earnedWeight());
        assertEquals(40, r.score());
        assertEquals(LineStatus.CORRECT, lineOf(r, "1001").status());
        assertEquals(LineStatus.WRONG_AMOUNT, lineOf(r, "1122").status());
        assertEquals(LineStatus.MISSING, lineOf(r, "6001").status());
    }

    @Test
    void 方向反识别为方向错() {
        var standard = List.of(std("1001", "库存现金", DebitCredit.DEBIT, "400", 100));
        var actuals = Map.of("1001", new ActualBalance("1001", Money.of("-400")));

        GradingResult r = engine.grade(standard, actuals);

        assertEquals(0, r.score());
        assertEquals(LineStatus.WRONG_DIRECTION, lineOf(r, "1001").status());
    }

    @Test
    void 缺标准答案拒绝判分() {
        var ex = assertThrows(BusinessException.class, () -> engine.grade(List.of(), Map.of()));
        assertEquals("STANDARD_NOT_SET", ex.getCode());
    }

    private static LineOutcome lineOf(GradingResult r, String code) {
        return r.lines().stream().filter(l -> l.accountCode().equals(code)).findFirst().orElseThrow();
    }
}
