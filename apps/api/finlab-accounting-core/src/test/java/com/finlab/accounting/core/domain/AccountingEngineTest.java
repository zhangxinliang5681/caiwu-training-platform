package com.finlab.accounting.core.domain;

import com.finlab.accounting.api.dto.VoucherDto;
import com.finlab.accounting.api.dto.VoucherEntryDto;
import com.finlab.common.BusinessException;
import com.finlab.common.Money;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** S1a 核算引擎领域核心测试：账证/账账/账表相符 + 数据闭环。 */
class AccountingEngineTest {

    // —— 一个最小工业科目表 ——
    private final Account cash      = new Account("1001", "库存现金", AccountElement.ASSET);
    private final Account bank      = new Account("1002", "银行存款", AccountElement.ASSET);
    private final Account ar        = new Account("1122", "应收账款", AccountElement.ASSET);
    private final Account capital   = new Account("4001", "实收资本", AccountElement.EQUITY);
    private final Account retained  = new Account("4104", "未分配利润", AccountElement.EQUITY);
    private final Account revenue   = new Account("6001", "主营业务收入", AccountElement.REVENUE);
    private final Account cost      = new Account("6401", "主营业务成本", AccountElement.EXPENSE);

    private Ledger newLedger() {
        return new Ledger(List.of(
            new AccountBalance(cash),
            new AccountBalance(bank, Money.of("100000")),     // 期初：银行 10 万
            new AccountBalance(ar),
            new AccountBalance(capital, Money.of("100000")),  // 期初：实收资本 10 万
            new AccountBalance(retained),
            new AccountBalance(revenue),
            new AccountBalance(cost)
        ));
    }

    private VoucherDto voucher(int no, VoucherEntryDto... entries) {
        return new VoucherDto(1L, "记", no, LocalDate.of(2026, 3, 1), 1, List.of(entries));
    }
    private VoucherEntryDto debit(String code, String amt)  { return new VoucherEntryDto("摘要", code, Money.of(amt), null); }
    private VoucherEntryDto credit(String code, String amt) { return new VoucherEntryDto("摘要", code, null, Money.of(amt)); }

    @Test
    void 不平衡凭证拒绝过账() {
        Ledger l = newLedger();
        VoucherDto bad = voucher(1, debit("1122", "1000"), credit("6001", "999"));
        BusinessException ex = assertThrows(BusinessException.class, () -> l.post(bad));
        assertEquals("VOUCHER_UNBALANCED", ex.getCode());
    }

    @Test
    void 记账后账账相符且试算平衡() {
        Ledger l = newLedger();
        l.post(voucher(1, debit("1122", "1000"), credit("6001", "1000")));   // 赊销
        l.post(voucher(2, debit("6401", "600"),  credit("1002", "600")));    // 结转成本(简化)

        // 账证相符：余额由凭证算得
        assertEquals(Money.of("99400"), l.of("1002").closing());   // 银行 100000-600
        assertEquals(Money.of("1000"),  l.of("1122").closing());   // 应收
        assertEquals(Money.of("1000"),  l.of("6001").closing());   // 收入
        assertEquals(Money.of("600"),   l.of("6401").closing());   // 成本

        // 试算平衡：发生额平衡 + 期末余额平衡
        assertTrue(TrialBalance.incurredBalanced(l));
        assertTrue(TrialBalance.closingBalanced(l.all()));
    }

    @Test
    void 三表勾稽_会计等式成立() {
        Ledger l = newLedger();
        l.post(voucher(1, debit("1122", "1000"), credit("6001", "1000")));
        l.post(voucher(2, debit("6401", "600"),  credit("1002", "600")));

        IncomeStatement is = new IncomeStatement(l.all());
        assertEquals(Money.of("400"), is.netProfit());            // 1000-600

        BalanceSheet bs = new BalanceSheet(l.all());
        assertEquals(Money.of("100400"), bs.totalAssets());       // 99400+1000
        assertEquals(Money.ZERO, bs.totalLiabilities());
        assertEquals(Money.of("100400"), bs.totalEquity());       // 100000+400
        assertTrue(bs.equationHolds());                           // 资产=负债+权益
    }

    @Test
    void 结转损益后等式仍成立且损益归零() {
        Ledger l = newLedger();
        l.post(voucher(1, debit("1122", "1000"), credit("6001", "1000")));
        l.post(voucher(2, debit("6401", "600"),  credit("1002", "600")));

        // 结转损益（数据闭环：再过一张机器生成的凭证）
        VoucherDto closing = ProfitCarryForward.buildClosingVoucher(
            1L, LocalDate.of(2026, 3, 31), l.all(), "4104");
        assertTrue(new Voucher(closing).isBalanced());            // 结转凭证自身平衡
        l.post(closing);

        assertEquals(Money.ZERO, l.of("6001").closing());         // 收入结平
        assertEquals(Money.ZERO, l.of("6401").closing());         // 成本结平
        assertEquals(Money.of("400"), l.of("4104").closing());    // 未分配利润 +400

        BalanceSheet bs = new BalanceSheet(l.all());
        assertEquals(Money.ZERO, new IncomeStatement(l.all()).netProfit());
        assertEquals(Money.of("100400"), bs.totalEquity());       // 100000+400(已并入权益)
        assertTrue(bs.equationHolds());
        assertTrue(TrialBalance.closingBalanced(l.all()));
    }
}
