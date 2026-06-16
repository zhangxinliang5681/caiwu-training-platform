package com.finlab.accounting;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.finlab.accounting.api.AccountingService;
import com.finlab.accounting.api.dto.VoucherDto;
import com.finlab.accounting.api.dto.VoucherEntryDto;
import com.finlab.accounting.core.infra.*;
import com.finlab.common.BusinessException;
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
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** S1a 持久化集成测试（真 MySQL）：记账落库/按方向更新余额/事务回滚。 */
@SpringBootTest
@Testcontainers
class AccountingPersistenceIT {

    @Container
    @ServiceConnection
    static MySQLContainer<?> mysql = new MySQLContainer<>("mysql:8.0");

    @Autowired AccountingService accountingService;
    @Autowired AccountSetMapper accountSetMapper;
    @Autowired AccountMapper accountMapper;
    @Autowired AccountBalanceMapper balanceMapper;
    @Autowired VoucherMapper voucherMapper;

    /** 直接插入一个 ACTIVE 账套（postVoucher 要求账套存在且未结账）。 */
    private long newActiveSet() {
        AccountSetPO s = new AccountSetPO();
        s.setTenantId(1L);
        s.setIndustry("MANUFACTURING");
        s.setPeriod("2026-03");
        s.setStatus("ACTIVE");
        s.setCreatedAt(LocalDateTime.now());
        accountSetMapper.insert(s);
        return s.getId();
    }

    private AccountPO seedAccount(long setId, String code, String name, String element, String direction) {
        AccountPO a = new AccountPO();
        a.setTenantId(1L);
        a.setAccountSetId(setId);
        a.setCode(code);
        a.setName(name);
        a.setElement(element);
        a.setDirection(direction);
        a.setIsLeaf(1);
        a.setCreatedAt(LocalDateTime.now());
        accountMapper.insert(a);
        return a;
    }

    private AccountBalancePO balance(long set, String period, Long accountId) {
        return balanceMapper.selectOne(Wrappers.<AccountBalancePO>lambdaQuery()
                .eq(AccountBalancePO::getAccountSetId, set)
                .eq(AccountBalancePO::getPeriod, period)
                .eq(AccountBalancePO::getAccountId, accountId));
    }

    @Test
    void 记账落库并按方向更新余额() {
        long set = newActiveSet();
        AccountPO ar = seedAccount(set, "1122", "应收账款", "ASSET", "DEBIT");
        AccountPO rev = seedAccount(set, "6001", "主营业务收入", "REVENUE", "CREDIT");

        Long vid = accountingService.postVoucher(new VoucherDto(set, "记", 1,
                LocalDate.of(2026, 3, 1), 1, List.of(
                        new VoucherEntryDto("赊销", "1122", Money.of("1000"), null),
                        new VoucherEntryDto("赊销", "6001", null, Money.of("1000")))));

        assertNotNull(vid);
        assertNotNull(voucherMapper.selectById(vid), "凭证头应落库");
        assertEquals(0, balance(set, "2026-03", ar.getId()).getClosing().compareTo(new BigDecimal("1000")));
        assertEquals(0, balance(set, "2026-03", rev.getId()).getClosing().compareTo(new BigDecimal("1000")));
    }

    @Test
    void 中途失败整笔回滚() {
        long set = newActiveSet();
        seedAccount(set, "1122", "应收账款", "ASSET", "DEBIT"); // 只建 1122，9999 不存在

        BusinessException ex = assertThrows(BusinessException.class, () ->
                accountingService.postVoucher(new VoucherDto(set, "记", 1,
                        LocalDate.of(2026, 3, 1), 1, List.of(
                                new VoucherEntryDto("x", "1122", Money.of("500"), null),
                                new VoucherEntryDto("x", "9999", null, Money.of("500"))))));

        assertEquals("ACCOUNT_NOT_FOUND", ex.getCode());

        Long cnt = voucherMapper.selectCount(Wrappers.<VoucherPO>lambdaQuery()
                .eq(VoucherPO::getAccountSetId, set));
        assertEquals(0L, cnt, "事务应整笔回滚，凭证头不残留");
    }
}
