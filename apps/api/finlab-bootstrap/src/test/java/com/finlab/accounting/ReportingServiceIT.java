package com.finlab.accounting;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.finlab.accounting.api.AccountSetService;
import com.finlab.accounting.api.AccountingService;
import com.finlab.accounting.api.ReportingService;
import com.finlab.accounting.api.ReportingService.*;
import com.finlab.accounting.api.dto.VoucherDto;
import com.finlab.accounting.api.dto.VoucherEntryDto;
import com.finlab.accounting.core.infra.CashFlowItemMapper;
import com.finlab.accounting.core.infra.CashFlowItemPO;
import com.finlab.common.DebitCredit;
import com.finlab.common.Money;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** S1b 账簿/报表读侧集成测试：建账→期初→激活→记账→查报表，验证账平表平（真 MySQL）。 */
@SpringBootTest
@Testcontainers
class ReportingServiceIT {

    @Container
    @ServiceConnection
    static MySQLContainer<?> mysql = new MySQLContainer<>("mysql:8.0");

    @Autowired AccountSetService accountSetService;
    @Autowired AccountingService accountingService;
    @Autowired ReportingService reportingService;
    @Autowired CashFlowItemMapper cfMapper;

    private static final String P = "2026-03";

    private Long buildActiveSet(long student) {
        Long set = accountSetService.createAccountSet(student, 1L, "MANUFACTURING", P);
        accountSetService.setOpeningBalance(set, "1002", DebitCredit.DEBIT, Money.of("100000"));   // 银行存款
        accountSetService.setOpeningBalance(set, "4001", DebitCredit.CREDIT, Money.of("100000"));  // 实收资本
        accountSetService.activate(set);
        return set;
    }

    private void post(long set, int no, VoucherEntryDto... es) {
        accountingService.postVoucher(new VoucherDto(set, "记", no, LocalDate.of(2026, 3, 1), 1, List.of(es)));
    }
    private VoucherEntryDto d(String code, String amt) { return new VoucherEntryDto("业务", code, Money.of(amt), null, null, cashCf(code)); }
    private VoucherEntryDto c(String code, String amt) { return new VoucherEntryDto("业务", code, null, Money.of(amt), null, cashCf(code)); }
    /** 现金类科目(1001/1002)自动挂现金流量项目(C01)，满足过账强制标注；非现金返回 null。 */
    private Long cashCf(String code) {
        if (!"1001".equals(code) && !"1002".equals(code)) return null;
        return cfMapper.selectOne(Wrappers.<CashFlowItemPO>lambdaQuery().eq(CashFlowItemPO::getCode, "C01")).getId();
    }

    @Test
    void 账平表平_三表勾稽() {
        long set = buildActiveSet(10L);
        post(set, 1, d("1122", "1000"), c("6001", "1000")); // 赊销
        post(set, 2, d("6401", "600"), c("1002", "600"));   // 结转成本(简化)

        // 科目余额表（试算平衡）
        TrialBalanceView tb = reportingService.trialBalance(set, P);
        assertTrue(tb.balanced(), "试算应平衡");
        assertEquals(0, tb.totalDebitClosing().compareTo(tb.totalCreditClosing()));

        // 利润表
        IncomeStatementView is = reportingService.incomeStatement(set, P);
        assertEquals(0, is.netProfit().compareTo(Money.of("400")));  // 1000-600

        // 资产负债表：资产=负债+权益，资产=99400(银行)+1000(应收)=100400
        BalanceSheetView bs = reportingService.balanceSheet(set, P);
        assertTrue(bs.equationHolds(), "会计等式应成立");
        assertEquals(0, bs.totalAssets().compareTo(Money.of("100400")));
        assertEquals(0, bs.totalEquity().compareTo(Money.of("100400"))); // 100000+400
    }

    @Test
    void 明细账逐笔余额() {
        long set = buildActiveSet(11L);
        post(set, 1, d("1122", "1000"), c("6001", "1000"));
        post(set, 2, d("6401", "600"), c("1002", "600"));

        SubsidiaryLedgerView bank = reportingService.subsidiaryLedger(set, P, "1002");
        assertEquals(0, bank.opening().compareTo(Money.of("100000")));
        assertEquals(1, bank.rows().size());                              // 仅 V2 动了银行
        LedgerRow row = bank.rows().get(0);
        assertEquals(0, row.credit().compareTo(Money.of("600")));
        assertEquals(0, row.balance().compareTo(Money.of("99400")));     // 100000-600
    }
}
