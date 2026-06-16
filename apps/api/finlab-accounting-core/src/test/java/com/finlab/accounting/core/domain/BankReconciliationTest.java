package com.finlab.accounting.core.domain;

import com.finlab.common.Money;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.finlab.accounting.core.domain.ReceiptPayment.PAYMENT;
import static com.finlab.accounting.core.domain.ReceiptPayment.RECEIPT;
import static org.junit.jupiter.api.Assertions.*;

/** S5a 出纳实训白盒：银行对账未达账项四分类 + 银行存款余额调节表调平。 */
class BankReconciliationTest {

    private ReconciliationEntry e(String ref, ReceiptPayment d, String amt) {
        return new ReconciliationEntry(ref, d, Money.of(amt));
    }

    @Test
    void 已达账项勾对_剩余未达按四类分类() {
        var company = List.of(
            e("C1", RECEIPT, "120000"),   // ↔ B1 已达
            e("C2", PAYMENT, "66000"),    // ↔ B2 已达
            e("C3", RECEIPT, "58000"),    // 企业已收银行未收
            e("C4", PAYMENT, "68400"));   // 企业已付银行未付
        var bank = List.of(
            e("B1", RECEIPT, "120000"),
            e("B2", PAYMENT, "66000"),
            e("B3", PAYMENT, "600"),      // 银行已付企业未付（代扣手续费）
            e("B4", RECEIPT, "12000"));   // 银行已收企业未收（代收）

        ReconciliationResult r = BankReconciliation.reconcile(company, bank);

        assertEquals(2, r.matched().size());
        assertEquals(4, r.outstanding().size());
        assertEquals(OutstandingType.COMPANY_RECEIVED_BANK_NOT, typeOf(r, "C3"));
        assertEquals(OutstandingType.COMPANY_PAID_BANK_NOT,     typeOf(r, "C4"));
        assertEquals(OutstandingType.BANK_PAID_COMPANY_NOT,     typeOf(r, "B3"));
        assertEquals(OutstandingType.BANK_RECEIVED_COMPANY_NOT, typeOf(r, "B4"));
        // 企业方/银行方未达各 2 笔
        assertEquals(2, r.outstandingOn(OutstandingType.Side.COMPANY).size());
        assertEquals(2, r.outstandingOn(OutstandingType.Side.BANK).size());
    }

    @Test
    void 余额调节表两侧调平() {
        var outstanding = List.of(
            new OutstandingItem(OutstandingType.BANK_RECEIVED_COMPANY_NOT, e("a", RECEIPT, "12000")), // 企业方 +
            new OutstandingItem(OutstandingType.BANK_PAID_COMPANY_NOT,     e("b", PAYMENT, "3600")),  // 企业方 −
            new OutstandingItem(OutstandingType.COMPANY_RECEIVED_BANK_NOT, e("c", RECEIPT, "18000")), // 银行方 +
            new OutstandingItem(OutstandingType.COMPANY_PAID_BANK_NOT,     e("d", PAYMENT, "6000")));  // 银行方 −

        var st = new BankReconciliationStatement(Money.of("226400"), Money.of("222800"), outstanding);

        assertEquals(Money.of("234800"), st.companyAdjusted());  // 226400+12000−3600
        assertEquals(Money.of("234800"), st.bankAdjusted());     // 222800+18000−6000
        assertEquals(Money.ZERO, st.difference());
        assertTrue(st.balanced());
    }

    @Test
    void 漏标一笔未达则不平且差额可定位() {
        // 漏标「银行已付企业未付 3600」→ 企业方少减 3600 → 企业方比银行方多 3600
        var outstanding = List.of(
            new OutstandingItem(OutstandingType.BANK_RECEIVED_COMPANY_NOT, e("a", RECEIPT, "12000")),
            new OutstandingItem(OutstandingType.COMPANY_RECEIVED_BANK_NOT, e("c", RECEIPT, "18000")),
            new OutstandingItem(OutstandingType.COMPANY_PAID_BANK_NOT,     e("d", PAYMENT, "6000")));

        var st = new BankReconciliationStatement(Money.of("226400"), Money.of("222800"), outstanding);

        assertFalse(st.balanced());
        assertEquals(Money.of("3600"), st.difference());
    }

    @Test
    void 对账到编表_端到端调平() {
        var company = List.of(
            e("C1", RECEIPT, "120000"), e("C2", PAYMENT, "66000"),
            e("C3", RECEIPT, "58000"),  e("C4", PAYMENT, "68400"));
        var bank = List.of(
            e("B1", RECEIPT, "120000"), e("B2", PAYMENT, "66000"),
            e("B3", PAYMENT, "600"),    e("B4", RECEIPT, "12000"));
        ReconciliationResult r = BankReconciliation.reconcile(company, bank);

        // 企业方 = 200000 + 12000(B4) − 600(B3) = 211400
        // 银行方 = 221800 + 58000(C3) − 68400(C4) = 211400
        var st = new BankReconciliationStatement(Money.of("200000"), Money.of("221800"), r.outstanding());

        assertTrue(st.balanced());
        assertEquals(Money.of("211400"), st.companyAdjusted());
        assertEquals(Money.of("211400"), st.bankAdjusted());
    }

    @Test
    void 金额非正拒绝构造() {
        assertThrows(IllegalArgumentException.class, () -> e("X", RECEIPT, "0"));
        assertThrows(IllegalArgumentException.class, () -> e("X", RECEIPT, "-1"));
    }

    private OutstandingType typeOf(ReconciliationResult r, String ref) {
        return r.outstanding().stream()
            .filter(o -> o.source().ref().equals(ref))
            .findFirst().orElseThrow().type();
    }
}
