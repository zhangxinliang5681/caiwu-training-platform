package com.finlab.accounting.core.support;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.finlab.accounting.core.domain.Account;
import com.finlab.accounting.core.domain.AccountBalance;
import com.finlab.accounting.core.domain.AccountElement;
import com.finlab.accounting.core.infra.AccountBalanceMapper;
import com.finlab.accounting.core.infra.AccountBalancePO;
import com.finlab.accounting.core.infra.AccountMapper;
import com.finlab.accounting.core.infra.AccountPO;
import com.finlab.common.Money;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** 读持久化科目余额并还原为领域对象（供报表汇总、期末结转复用）。 */
@Component
public class AccountBalanceQuery {

    private final AccountBalanceMapper balanceMapper;
    private final AccountMapper accountMapper;

    public AccountBalanceQuery(AccountBalanceMapper balanceMapper, AccountMapper accountMapper) {
        this.balanceMapper = balanceMapper;
        this.accountMapper = accountMapper;
    }

    public List<AccountBalance> load(Long accountSetId, String period) {
        List<AccountBalancePO> bals = balanceMapper.selectList(Wrappers.<AccountBalancePO>lambdaQuery()
                .eq(AccountBalancePO::getAccountSetId, accountSetId)
                .eq(AccountBalancePO::getPeriod, period));
        List<AccountBalance> out = new ArrayList<>();
        if (bals.isEmpty()) return out;
        List<Long> accIds = bals.stream().map(AccountBalancePO::getAccountId).distinct().toList();
        Map<Long, AccountPO> accMap = accountMapper.selectBatchIds(accIds).stream()
                .collect(Collectors.toMap(AccountPO::getId, a -> a));
        for (AccountBalancePO b : bals) {
            AccountPO ap = accMap.get(b.getAccountId());
            if (ap == null) continue;
            Account acc = new Account(ap.getCode(), ap.getName(), AccountElement.valueOf(ap.getElement()));
            AccountBalance dom = new AccountBalance(acc, new Money(b.getOpening()));
            dom.addDebit(new Money(b.getDebitIncurred()));
            dom.addCredit(new Money(b.getCreditIncurred()));
            out.add(dom);
        }
        return out;
    }
}
