package com.finlab.accounting;

import com.finlab.accounting.api.*;
import com.finlab.accounting.api.dto.BankStatementDto;
import com.finlab.accounting.api.dto.ReceiptPaymentDto;
import com.finlab.accounting.api.dto.VoucherDto;
import com.finlab.accounting.api.dto.VoucherEntryDto;
import com.finlab.common.DebitCredit;
import com.finlab.common.Money;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * S5a 出纳实训集成测试（真 MySQL）：收付单→出纳日记账→账账核对→银行对账→余额调节表调平。
 * 设计：期初 1002=100000；收 120000、付 66000 → 出纳银行日记账期末 154000，与总账 1002 期末相符。
 * 对账单(期末 231400) 制造三笔未达 → 两侧调节后均 165400 调平。
 */
@SpringBootTest
@Testcontainers
class CashierReconciliationIT {

    @Container
    @ServiceConnection
    static MySQLContainer<?> mysql = new MySQLContainer<>("mysql:8.0");

    @Autowired AccountSetService accountSetService;
    @Autowired AccountingService accountingService;
    @Autowired CashierService cashierService;
    @Autowired ReconciliationService reconciliationService;

    private static final String P = "2026-06";
    private static final LocalDate D = LocalDate.of(2026, 6, 18);

    private long buildActiveSet(long student) {
        long set = accountSetService.createAccountSet(student, 1L, "MANUFACTURING", P);
        accountSetService.setOpeningBalance(set, "1002", DebitCredit.DEBIT, Money.of("100000"));
        accountSetService.setOpeningBalance(set, "4001", DebitCredit.CREDIT, Money.of("100000"));
        accountSetService.activate(set);
        return set;
    }

    private ReceiptPaymentDto bank(String dir, String summary, String amt) {
        return new ReceiptPaymentDto("BANK", dir, D, summary, Money.of(amt), "对方", "电汇", "NO");
    }

    @Test
    void 账账核对相符() {
        long set = buildActiveSet(50L);
        // 会计端凭证（总账 1002）：收 120000 / 付 66000
        accountingService.postVoucher(new VoucherDto(set, "记", 1, D, 1, List.of(
                new VoucherEntryDto("收销货款", "1002", Money.of("120000"), null),
                new VoucherEntryDto("收销货款", "6001", null, Money.of("120000")))));
        accountingService.postVoucher(new VoucherDto(set, "记", 2, D, 1, List.of(
                new VoucherEntryDto("付款", "6401", Money.of("66000"), null),
                new VoucherEntryDto("付款", "1002", null, Money.of("66000")))));
        // 出纳端收付单（出纳银行日记账）：同一批业务
        cashierService.recordReceiptPayment(set, P, bank("RECEIPT", "收销货款", "120000"));
        cashierService.recordReceiptPayment(set, P, bank("PAYMENT", "付款", "66000"));

        CashierService.CashierJournalView j = cashierService.cashierJournal(set, P, "BANK");
        assertEquals(Money.of("154000"), j.closing());       // 100000+120000-66000
        assertEquals(2, j.rows().size());

        CashierService.BookCheckView c = cashierService.bankBookCheck(set, P);
        assertEquals(Money.of("154000"), c.cashierJournalClosing());
        assertEquals(Money.of("154000"), c.generalLedgerClosing());
        assertTrue(c.reconciled(), "出纳银行日记账与总账 1002 应账账相符");
    }

    @Test
    void 银行对账_未达四分类_余额调节表调平() {
        long set = buildActiveSet(51L);
        accountingService.postVoucher(new VoucherDto(set, "记", 1, D, 1, List.of(
                new VoucherEntryDto("收销货款", "1002", Money.of("120000"), null),
                new VoucherEntryDto("收销货款", "6001", null, Money.of("120000")))));
        accountingService.postVoucher(new VoucherDto(set, "记", 2, D, 1, List.of(
                new VoucherEntryDto("付款", "6401", Money.of("66000"), null),
                new VoucherEntryDto("付款", "1002", null, Money.of("66000")))));
        cashierService.recordReceiptPayment(set, P, bank("RECEIPT", "收销货款", "120000")); // ↔ B1 已达
        cashierService.recordReceiptPayment(set, P, bank("PAYMENT", "付款", "66000"));     // 企业已付银行未付

        // 银行对账单：进账120000(达) + 代扣手续费600(银行已付企业未付) + 代收12000(银行已收企业未收)；期末 231400
        reconciliationService.recordBankStatement(set, new BankStatementDto(P, Money.of("231400"), "MANUAL", List.of(
                new BankStatementDto.Line(D, "进账", "RECEIPT", Money.of("120000"), "天工"),
                new BankStatementDto.Line(D, "代扣手续费", "PAYMENT", Money.of("600"), "银行"),
                new BankStatementDto.Line(D, "代收", "RECEIPT", Money.of("12000"), "丙公司"))));

        ReconciliationService.BankReconciliationView v = reconciliationService.reconcile(set, P);

        assertEquals(Money.of("154000"), v.companyBalance());
        assertEquals(Money.of("231400"), v.bankBalance());
        assertEquals(Money.of("165400"), v.companyAdjusted());   // 154000+12000-600
        assertEquals(Money.of("165400"), v.bankAdjusted());      // 231400-66000
        assertEquals(Money.ZERO, v.difference());
        assertTrue(v.balanced(), "余额调节表两侧应调平");

        // 三笔未达，类别正确
        assertEquals(3, v.outstanding().size());
        assertTrue(hasType(v, "COMPANY_PAID_BANK_NOT"));     // 付款 66000 未达
        assertTrue(hasType(v, "BANK_PAID_COMPANY_NOT"));     // 手续费 600
        assertTrue(hasType(v, "BANK_RECEIVED_COMPANY_NOT")); // 代收 12000

        // 幂等：再对账一次仍调平、未达不重复
        ReconciliationService.BankReconciliationView again = reconciliationService.reconcile(set, P);
        assertTrue(again.balanced());
        assertEquals(3, again.outstanding().size());
    }

    private boolean hasType(ReconciliationService.BankReconciliationView v, String type) {
        return v.outstanding().stream().anyMatch(o -> o.type().equals(type));
    }
}
