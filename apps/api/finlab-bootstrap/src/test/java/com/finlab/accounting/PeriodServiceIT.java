package com.finlab.accounting;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.finlab.accounting.api.*;
import com.finlab.accounting.api.ReportingService.BalanceSheetView;
import com.finlab.accounting.api.ReportingService.IncomeStatementView;
import com.finlab.accounting.api.ReportingService.SubsidiaryLedgerView;
import com.finlab.accounting.api.dto.VoucherDto;
import com.finlab.accounting.api.dto.VoucherEntryDto;
import com.finlab.accounting.core.infra.CashFlowItemMapper;
import com.finlab.accounting.core.infra.CashFlowItemPO;
import com.finlab.common.BusinessException;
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

/** S1b 期末处理集成测试（真 MySQL）：结转损益、结账拦截、反结账。 */
@SpringBootTest
@Testcontainers
class PeriodServiceIT {

    @Container
    @ServiceConnection
    static MySQLContainer<?> mysql = new MySQLContainer<>("mysql:8.0");

    @Autowired AccountSetService accountSetService;
    @Autowired AccountingService accountingService;
    @Autowired PeriodService periodService;
    @Autowired ReportingService reportingService;
    @Autowired CashFlowItemMapper cfMapper;

    private static final String P = "2026-03";

    private long buildActiveSet(long student) {
        long set = accountSetService.createAccountSet(student, 1L, "MANUFACTURING", P);
        accountSetService.setOpeningBalance(set, "1002", DebitCredit.DEBIT, Money.of("100000"));
        accountSetService.setOpeningBalance(set, "4001", DebitCredit.CREDIT, Money.of("100000"));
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
    void 现金类未标注现金流量项目_拒绝过账() {
        long set = buildActiveSet(39L);
        // 借 6401 管理费用 / 贷 1002 银行存款（未挂现金流量项目）→ 强制标注拒绝过账
        BusinessException ex = assertThrows(BusinessException.class, () ->
                accountingService.postVoucher(new VoucherDto(set, "记", 9, LocalDate.of(2026, 3, 1), 1, List.of(
                        new VoucherEntryDto("付费", "6401", Money.of("600"), null),
                        new VoucherEntryDto("付费", "1002", null, Money.of("600"))))));
        assertEquals("VOUCHER_CASHFLOW_UNTAGGED", ex.getCode());
    }

    @Test
    void 结转损益后损益归零且利润入未分配() {
        long set = buildActiveSet(30L);
        post(set, 1, d("1122", "1000"), c("6001", "1000"));
        post(set, 2, d("6401", "600"), c("1002", "600"));

        Long vid = periodService.carryForwardProfit(set, P);
        assertNotNull(vid);

        IncomeStatementView is = reportingService.incomeStatement(set, P);
        assertEquals(0, is.netProfit().compareTo(Money.ZERO), "结转后净利润应归零");

        BalanceSheetView bs = reportingService.balanceSheet(set, P);
        assertTrue(bs.equationHolds());
        assertEquals(0, bs.totalEquity().compareTo(Money.of("100400")));

        SubsidiaryLedgerView retained = reportingService.subsidiaryLedger(set, P, "4104");
        Money last = retained.rows().get(retained.rows().size() - 1).balance();
        assertEquals(0, last.compareTo(Money.of("400")), "未分配利润应为净利润 400");
    }

    @Test
    void 结账后禁止记账_反结账后恢复() {
        long set = buildActiveSet(31L);
        post(set, 1, d("1122", "500"), c("6001", "500"));

        periodService.closePeriod(set, P);
        BusinessException ex = assertThrows(BusinessException.class,
                () -> post(set, 2, d("1122", "100"), c("6001", "100")));
        assertEquals("PERIOD_CLOSED", ex.getCode());

        periodService.reopenPeriod(set, P);
        assertDoesNotThrow(() -> post(set, 3, d("1122", "100"), c("6001", "100")));
    }
}
