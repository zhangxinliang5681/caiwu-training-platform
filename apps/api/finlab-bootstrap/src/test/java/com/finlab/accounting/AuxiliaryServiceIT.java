package com.finlab.accounting;

import com.finlab.accounting.api.*;
import com.finlab.accounting.api.ReportingService.AuxiliaryBalanceRow;
import com.finlab.accounting.api.ReportingService.AuxiliaryBalanceView;
import com.finlab.accounting.api.dto.VoucherDto;
import com.finlab.accounting.api.dto.VoucherEntryDto;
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

/** S1b 辅助核算集成测试（真 MySQL）：按客户记应收 + 辅助余额查询 + 类型校验。 */
@SpringBootTest
@Testcontainers
class AuxiliaryServiceIT {

    @Container
    @ServiceConnection
    static MySQLContainer<?> mysql = new MySQLContainer<>("mysql:8.0");

    @Autowired AccountSetService accountSetService;
    @Autowired AccountingService accountingService;
    @Autowired AuxiliaryService auxiliaryService;
    @Autowired ReportingService reportingService;

    private static final String P = "2026-03";
    private static final LocalDate D = LocalDate.of(2026, 3, 1);

    private long buildActiveSet(long student) {
        long set = accountSetService.createAccountSet(student, 1L, "MANUFACTURING", P);
        accountSetService.setOpeningBalance(set, "1002", DebitCredit.DEBIT, Money.of("100000"));
        accountSetService.setOpeningBalance(set, "4001", DebitCredit.CREDIT, Money.of("100000"));
        accountSetService.activate(set);
        return set;
    }

    @Test
    void 应收按客户辅助核算() {
        long set = buildActiveSet(40L);
        Long cust = auxiliaryService.createItem(set, "CUSTOMER", "C001", "甲公司");

        // 赊销给甲公司：应收账款(1122,挂客户) 借 1000 / 主营业务收入 贷 1000
        accountingService.postVoucher(new VoucherDto(set, "记", 1, D, 1, List.of(
                new VoucherEntryDto("赊销", "1122", Money.of("1000"), null, cust),
                new VoucherEntryDto("赊销", "6001", null, Money.of("1000")))));

        AuxiliaryBalanceView v = reportingService.auxiliaryBalances(set, P, "1122");
        assertEquals(1, v.rows().size());
        AuxiliaryBalanceRow r = v.rows().get(0);
        assertEquals("C001", r.auxCode());
        assertEquals("CUSTOMER", r.auxType());
        assertEquals(0, r.closing().compareTo(Money.of("1000")), "甲公司应收余额应为 1000");
    }

    @Test
    void 辅助类型不符被拒() {
        long set = buildActiveSet(41L);
        Long dept = auxiliaryService.createItem(set, "DEPARTMENT", "D001", "销售部");

        // 1122 应收需 CUSTOMER，却挂了 DEPARTMENT 项 → AUX_TYPE_MISMATCH
        BusinessException ex = assertThrows(BusinessException.class, () ->
                accountingService.postVoucher(new VoucherDto(set, "记", 1, D, 1, List.of(
                        new VoucherEntryDto("x", "1122", Money.of("500"), null, dept),
                        new VoucherEntryDto("x", "6001", null, Money.of("500"))))));
        assertEquals("AUX_TYPE_MISMATCH", ex.getCode());
    }
}
