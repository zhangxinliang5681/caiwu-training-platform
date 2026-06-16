package com.finlab.accounting.core;

import com.finlab.accounting.api.AccountingService;
import com.finlab.accounting.api.PeriodService;
import com.finlab.accounting.api.dto.VoucherDto;
import com.finlab.accounting.core.domain.AccountBalance;
import com.finlab.accounting.core.domain.ProfitCarryForward;
import com.finlab.accounting.core.infra.AccountSetMapper;
import com.finlab.accounting.core.infra.AccountSetPO;
import com.finlab.accounting.core.support.AccountBalanceQuery;
import com.finlab.common.BusinessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

/** 期末处理实现。结转复用 ProfitCarryForward 领域逻辑 + AccountingService.postVoucher 落库。 */
@Service
public class PeriodServiceImpl implements PeriodService {

    /** 未分配利润科目（模板 COMMON 中的 4104 利润分配）。 */
    private static final String RETAINED_CODE = "4104";

    private final AccountSetMapper accountSetMapper;
    private final AccountBalanceQuery balanceQuery;
    private final AccountingService accountingService;

    public PeriodServiceImpl(AccountSetMapper accountSetMapper, AccountBalanceQuery balanceQuery,
                             AccountingService accountingService) {
        this.accountSetMapper = accountSetMapper;
        this.balanceQuery = balanceQuery;
        this.accountingService = accountingService;
    }

    @Override
    @Transactional
    public Long carryForwardProfit(Long accountSetId, String period) {
        requireActive(accountSetId);
        List<AccountBalance> balances = balanceQuery.load(accountSetId, period);
        LocalDate date = LocalDate.parse(period + "-01");
        VoucherDto closing = ProfitCarryForward.buildClosingVoucher(accountSetId, date, balances, RETAINED_CODE);
        if (closing.entries().isEmpty()) {
            throw new BusinessException("NOTHING_TO_CARRY", "无损益可结转");
        }
        // 经 postVoucher 落库（借贷平衡校验 + 余额更新 + 事件）；此时账套仍 ACTIVE
        return accountingService.postVoucher(closing);
    }

    @Override
    @Transactional
    public void closePeriod(Long accountSetId, String period) {
        AccountSetPO set = requireActive(accountSetId);
        set.setStatus("CLOSED");
        accountSetMapper.updateById(set);
    }

    @Override
    @Transactional
    public void reopenPeriod(Long accountSetId, String period) {
        AccountSetPO set = accountSetMapper.selectById(accountSetId);
        if (set == null) throw new BusinessException("ACCOUNT_SET_NOT_FOUND", "账套不存在：" + accountSetId);
        if (!"CLOSED".equals(set.getStatus())) {
            throw new BusinessException("ACCOUNT_SET_NOT_CLOSED", "账套未结账，无需反结账");
        }
        set.setStatus("ACTIVE");
        accountSetMapper.updateById(set);
    }

    private AccountSetPO requireActive(Long accountSetId) {
        AccountSetPO set = accountSetMapper.selectById(accountSetId);
        if (set == null) throw new BusinessException("ACCOUNT_SET_NOT_FOUND", "账套不存在：" + accountSetId);
        if (!"ACTIVE".equals(set.getStatus())) {
            throw new BusinessException("ACCOUNT_SET_NOT_ACTIVE", "账套非激活状态，当前：" + set.getStatus());
        }
        return set;
    }
}
