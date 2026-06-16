package com.finlab.accounting.core.domain;

import com.finlab.common.Money;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import static com.finlab.accounting.core.domain.OutstandingType.*;
import static com.finlab.accounting.core.domain.ReceiptPayment.PAYMENT;
import static com.finlab.accounting.core.domain.ReceiptPayment.RECEIPT;
import static org.junit.jupiter.api.Assertions.*;

/** S5a 出纳实训白盒：银行对账确定性判分（结果比对 + 权重，BigDecimal HALF_UP）。 */
class ReconciliationGradingTest {

    // 标准答案：调平@165400(权重40) + 三笔标准未达(各20)，总权重 100。
    private ReconciliationGrading.Standard standard() {
        return new ReconciliationGrading.Standard(true, Money.of("165400"), 40, List.of(
                new ReconciliationGrading.StandardOutstanding("COMPANY_PAID_BANK_NOT", Money.of("66000"), 20),
                new ReconciliationGrading.StandardOutstanding("BANK_PAID_COMPANY_NOT", Money.of("600"), 20),
                new ReconciliationGrading.StandardOutstanding("BANK_RECEIVED_COMPANY_NOT", Money.of("12000"), 20)));
    }

    private OutstandingItem oi(OutstandingType t, String amt) {
        ReceiptPayment d = (t == COMPANY_RECEIVED_BANK_NOT || t == BANK_RECEIVED_COMPANY_NOT) ? RECEIPT : PAYMENT;
        return new OutstandingItem(t, new ReconciliationEntry("x", d, Money.of(amt)));
    }

    @Test
    void 全对调平满分() {
        var out = List.of(oi(COMPANY_PAID_BANK_NOT, "66000"), oi(BANK_PAID_COMPANY_NOT, "600"), oi(BANK_RECEIVED_COMPANY_NOT, "12000"));
        var stmt = new BankReconciliationStatement(Money.of("154000"), Money.of("231400"), out);
        assertTrue(stmt.balanced());

        var r = ReconciliationGrading.grade(standard(), stmt, new ReconciliationResult(List.of(), out));

        assertEquals(0, r.score().compareTo(new BigDecimal("100.00")));
        assertEquals(100, r.totalWeight());
        assertEquals(100, r.earnedWeight());
    }

    @Test
    void 漏标未达且未平_部分扣分() {
        var out = List.of(oi(COMPANY_PAID_BANK_NOT, "66000"), oi(BANK_RECEIVED_COMPANY_NOT, "12000")); // 漏「银行已付企业未付 600」
        var stmt = new BankReconciliationStatement(Money.of("154000"), Money.of("231400"), out);
        assertFalse(stmt.balanced());

        var r = ReconciliationGrading.grade(standard(), stmt, new ReconciliationResult(List.of(), out));

        assertEquals(0, r.score().compareTo(new BigDecimal("40.00")), "调平0 + 已识别2项×20 = 40");
        assertTrue(r.lines().stream().anyMatch(l -> l.key().equals("OUT:BANK_PAID_COMPANY_NOT") && l.status().equals("MISSING")));
        assertTrue(r.lines().stream().anyMatch(l -> l.key().equals("BALANCE") && l.status().equals("WRONG")));
    }

    @Test
    void 多识别未达_不倒扣不加分() {
        var correct = List.of(oi(COMPANY_PAID_BANK_NOT, "66000"), oi(BANK_PAID_COMPANY_NOT, "600"), oi(BANK_RECEIVED_COMPANY_NOT, "12000"));
        var stmt = new BankReconciliationStatement(Money.of("154000"), Money.of("231400"), correct);
        var actualOut = new ArrayList<>(correct);
        actualOut.add(oi(COMPANY_RECEIVED_BANK_NOT, "5000")); // 多标一笔

        var r = ReconciliationGrading.grade(standard(), stmt, new ReconciliationResult(List.of(), actualOut));

        assertEquals(0, r.score().compareTo(new BigDecimal("100.00")));
        assertTrue(r.lines().stream().anyMatch(l -> l.status().equals("EXTRA")));
    }
}
