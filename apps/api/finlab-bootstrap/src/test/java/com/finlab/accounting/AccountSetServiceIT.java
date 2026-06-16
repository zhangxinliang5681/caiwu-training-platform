package com.finlab.accounting;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.finlab.accounting.api.AccountSetService;
import com.finlab.accounting.core.infra.AccountMapper;
import com.finlab.accounting.core.infra.AccountPO;
import com.finlab.accounting.core.infra.AccountSetMapper;
import com.finlab.accounting.core.infra.AccountSetPO;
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

import static org.junit.jupiter.api.Assertions.*;

/** S1b 建账+期初集成测试（真 MySQL）。 */
@SpringBootTest
@Testcontainers
class AccountSetServiceIT {

    @Container
    @ServiceConnection
    static MySQLContainer<?> mysql = new MySQLContainer<>("mysql:8.0");

    @Autowired AccountSetService accountSetService;
    @Autowired AccountMapper accountMapper;
    @Autowired AccountSetMapper accountSetMapper;

    private AccountPO account(long setId, String code) {
        return accountMapper.selectOne(Wrappers.<AccountPO>lambdaQuery()
                .eq(AccountPO::getAccountSetId, setId)
                .eq(AccountPO::getCode, code));
    }

    @Test
    void 建账复制行业模板() {
        Long setId = accountSetService.createAccountSet(1L, 1L, "MANUFACTURING", "2026-03");
        assertNotNull(setId);

        Long cnt = accountMapper.selectCount(Wrappers.<AccountPO>lambdaQuery()
                .eq(AccountPO::getAccountSetId, setId));
        assertTrue(cnt > 20, "应复制通用+工业科目");
        assertNotNull(account(setId, "1002"), "通用科目 银行存款 应在");
        assertNotNull(account(setId, "5001"), "工业特有 生产成本 应在");
        assertNull(account(setId, "9999"), "不存在的科目不应出现");
    }

    @Test
    void 期初试算平衡与激活() {
        Long setId = accountSetService.createAccountSet(2L, 1L, "COMMERCE", "2026-03");
        accountSetService.setOpeningBalance(setId, "1002", DebitCredit.DEBIT, Money.of("100000"));
        assertFalse(accountSetService.isOpeningBalanced(setId), "只录借方应不平");

        accountSetService.setOpeningBalance(setId, "4001", DebitCredit.CREDIT, Money.of("100000"));
        assertTrue(accountSetService.isOpeningBalanced(setId), "借贷相等应平");

        accountSetService.activate(setId);
        AccountSetPO set = accountSetMapper.selectById(setId);
        assertEquals("ACTIVE", set.getStatus());
    }

    @Test
    void 期初不平不能激活() {
        Long setId = accountSetService.createAccountSet(3L, 1L, "SERVICE", "2026-03");
        accountSetService.setOpeningBalance(setId, "1002", DebitCredit.DEBIT, Money.of("5000"));

        BusinessException ex = assertThrows(BusinessException.class, () -> accountSetService.activate(setId));
        assertEquals("OPENING_UNBALANCED", ex.getCode());
    }
}
