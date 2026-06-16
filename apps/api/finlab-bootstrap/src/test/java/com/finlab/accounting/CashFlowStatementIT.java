package com.finlab.accounting;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.finlab.accounting.api.AccountSetService;
import com.finlab.accounting.api.AccountingService;
import com.finlab.accounting.api.ReportingService;
import com.finlab.accounting.api.ReportingService.CashFlowSection;
import com.finlab.accounting.api.ReportingService.CashFlowStatementView;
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

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** S1b 现金流量表集成测试（真 MySQL，直接法）。 */
@SpringBootTest
@Testcontainers
class CashFlowStatementIT {

    @Container
    @ServiceConnection
    static MySQLContainer<?> mysql = new MySQLContainer<>("mysql:8.0");

    @Autowired AccountSetService accountSetService;
    @Autowired AccountingService accountingService;
    @Autowired ReportingService reportingService;
    @Autowired CashFlowItemMapper cashFlowItemMapper;

    private static final String P = "2026-03";
    private static final LocalDate D = LocalDate.of(2026, 3, 1);

    private long itemId(String code) {
        return cashFlowItemMapper.selectOne(Wrappers.<CashFlowItemPO>lambdaQuery()
                .eq(CashFlowItemPO::getCode, code)).getId();
    }

    @Test
    void 现金流量表直接法与货币资金勾稽() {
        long set = accountSetService.createAccountSet(50L, 1L, "MANUFACTURING", P);
        accountSetService.setOpeningBalance(set, "1002", DebitCredit.DEBIT, Money.of("100000"));
        accountSetService.setOpeningBalance(set, "4001", DebitCredit.CREDIT, Money.of("100000"));
        accountSetService.activate(set);

        long c01 = itemId("C01"); // 销售商品收到的现金
        long c04 = itemId("C04"); // 购买商品支付的现金

        // 销售收现：银行存款 借 1000（挂 C01）/ 主营业务收入 贷 1000
        accountingService.postVoucher(new VoucherDto(set, "记", 1, D, 1, List.of(
                new VoucherEntryDto("销售收现", "1002", Money.of("1000"), null, null, c01),
                new VoucherEntryDto("销售收现", "6001", null, Money.of("1000")))));
        // 采购付现：库存商品 借 600 / 银行存款 贷 600（挂 C04）
        accountingService.postVoucher(new VoucherDto(set, "记", 2, D, 1, List.of(
                new VoucherEntryDto("采购付现", "1405", Money.of("600"), null),
                new VoucherEntryDto("采购付现", "1002", null, Money.of("600"), null, c04))));

        CashFlowStatementView v = reportingService.cashFlowStatement(set, P);

        assertEquals(0, v.netIncrease().compareTo(Money.of("400")), "现金净增加 1000-600=400");
        assertEquals(0, v.cashNetChangeByBalance().compareTo(Money.of("400")), "货币资金变动也应 400");
        assertTrue(v.reconciled(), "现金流量净额应与货币资金变动勾稽");

        CashFlowSection op = v.sections().stream()
                .filter(s -> s.activity().equals("OPERATING")).findFirst().orElseThrow();
        assertEquals(2, op.lines().size(), "经营活动两行：收现/付现");
        assertEquals(0, op.netAmount().compareTo(Money.of("400")));
    }
}
