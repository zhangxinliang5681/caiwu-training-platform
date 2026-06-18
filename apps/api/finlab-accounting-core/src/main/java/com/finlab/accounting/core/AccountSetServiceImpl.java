package com.finlab.accounting.core;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.finlab.accounting.api.AccountSetService;
import com.finlab.accounting.api.dto.AccountSetView;
import com.finlab.accounting.api.dto.AccountView;
import com.finlab.accounting.core.infra.*;
import com.finlab.common.BusinessException;
import com.finlab.common.CurrentContext;
import com.finlab.common.DebitCredit;
import com.finlab.common.Money;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** 建账与期初实现：建账复制科目模板；期初余额录入与试算平衡；激活时按期初初始化科目余额。 */
@Service
public class AccountSetServiceImpl implements AccountSetService {

    private static final BigDecimal Z = BigDecimal.ZERO.setScale(2);

    private final AccountSetMapper accountSetMapper;
    private final CoaTemplateAccountMapper templateMapper;
    private final AccountMapper accountMapper;
    private final OpeningBalanceMapper openingMapper;
    private final AccountBalanceMapper balanceMapper;

    public AccountSetServiceImpl(AccountSetMapper accountSetMapper, CoaTemplateAccountMapper templateMapper,
                                 AccountMapper accountMapper, OpeningBalanceMapper openingMapper,
                                 AccountBalanceMapper balanceMapper) {
        this.accountSetMapper = accountSetMapper;
        this.templateMapper = templateMapper;
        this.accountMapper = accountMapper;
        this.openingMapper = openingMapper;
        this.balanceMapper = balanceMapper;
    }

    @Override
    @Transactional
    public Long createAccountSet(Long studentId, Long caseId, String industry, String period) {
        AccountSetPO set = new AccountSetPO();
        set.setTenantId(CurrentContext.tenantId());
        set.setStudentId(studentId);
        set.setCaseId(caseId);
        set.setIndustry(industry);
        set.setPeriod(period);
        set.setStatus("BUILDING");
        set.setCreatedAt(LocalDateTime.now());
        accountSetMapper.insert(set);

        // 复制 COMMON + 所选行业 的科目模板到账套
        List<CoaTemplateAccountPO> tpl = templateMapper.selectList(Wrappers.<CoaTemplateAccountPO>lambdaQuery()
                .in(CoaTemplateAccountPO::getIndustry, List.of("COMMON", industry)));
        for (CoaTemplateAccountPO t : tpl) {
            AccountPO a = new AccountPO();
            a.setTenantId(CurrentContext.tenantId());
            a.setAccountSetId(set.getId());
            a.setCode(t.getCode());
            a.setName(t.getName());
            a.setElement(t.getElement());
            a.setDirection(t.getDirection());
            a.setAuxType(t.getAuxType());
            a.setIsLeaf(t.getIsLeaf() == null ? 1 : t.getIsLeaf());
            a.setCreatedAt(LocalDateTime.now());
            accountMapper.insert(a);
        }
        return set.getId();
    }

    @Override
    public List<AccountSetView> listAccountSets() {
        return accountSetMapper.selectList(Wrappers.<AccountSetPO>lambdaQuery()
                        .orderByDesc(AccountSetPO::getId)).stream()
                .map(s -> new AccountSetView(s.getId(), s.getStudentId(), s.getCaseId(),
                        s.getIndustry(), s.getPeriod(), s.getStatus()))
                .toList();
    }

    @Override
    public List<AccountView> listAccounts(Long accountSetId) {
        return accountMapper.selectList(Wrappers.<AccountPO>lambdaQuery()
                        .eq(AccountPO::getAccountSetId, accountSetId)
                        .orderByAsc(AccountPO::getCode)).stream()
                .map(a -> new AccountView(a.getCode(), a.getName(), a.getElement(), a.getDirection(), a.getAuxType()))
                .toList();
    }

    @Override
    @Transactional
    public void setOpeningBalance(Long accountSetId, String accountCode, DebitCredit direction, Money amount) {
        AccountPO acc = accountMapper.selectOne(Wrappers.<AccountPO>lambdaQuery()
                .eq(AccountPO::getAccountSetId, accountSetId)
                .eq(AccountPO::getCode, accountCode));
        if (acc == null) throw new BusinessException("ACCOUNT_NOT_FOUND", "科目不存在：" + accountCode);

        OpeningBalancePO ob = openingMapper.selectOne(Wrappers.<OpeningBalancePO>lambdaQuery()
                .eq(OpeningBalancePO::getAccountSetId, accountSetId)
                .eq(OpeningBalancePO::getAccountId, acc.getId()));
        if (ob == null) {
            ob = new OpeningBalancePO();
            ob.setTenantId(CurrentContext.tenantId());
            ob.setAccountSetId(accountSetId);
            ob.setAccountId(acc.getId());
            ob.setCreatedAt(LocalDateTime.now());
            ob.setDirection(direction.name());
            ob.setAmount(amount.value());
            openingMapper.insert(ob);
        } else {
            ob.setDirection(direction.name());
            ob.setAmount(amount.value());
            openingMapper.updateById(ob);
        }
    }

    @Override
    public boolean isOpeningBalanced(Long accountSetId) {
        List<OpeningBalancePO> list = openingMapper.selectList(Wrappers.<OpeningBalancePO>lambdaQuery()
                .eq(OpeningBalancePO::getAccountSetId, accountSetId));
        BigDecimal debit = Z, credit = Z;
        for (OpeningBalancePO ob : list) {
            if (DebitCredit.DEBIT.name().equals(ob.getDirection())) debit = debit.add(ob.getAmount());
            else credit = credit.add(ob.getAmount());
        }
        return debit.compareTo(credit) == 0;
    }

    @Override
    @Transactional
    public void activate(Long accountSetId) {
        if (!isOpeningBalanced(accountSetId)) {
            throw new BusinessException("OPENING_UNBALANCED", "期初试算不平衡，无法激活");
        }
        AccountSetPO set = accountSetMapper.selectById(accountSetId);
        if (set == null) throw new BusinessException("ACCOUNT_SET_NOT_FOUND", "账套不存在：" + accountSetId);

        // 按期初余额初始化科目余额（自然方向），供后续记账累计
        List<OpeningBalancePO> openings = openingMapper.selectList(Wrappers.<OpeningBalancePO>lambdaQuery()
                .eq(OpeningBalancePO::getAccountSetId, accountSetId));
        for (OpeningBalancePO ob : openings) {
            AccountBalancePO bal = new AccountBalancePO();
            bal.setTenantId(CurrentContext.tenantId());
            bal.setAccountSetId(accountSetId);
            bal.setPeriod(set.getPeriod());
            bal.setAccountId(ob.getAccountId());
            bal.setOpening(ob.getAmount());
            bal.setDebitIncurred(Z);
            bal.setCreditIncurred(Z);
            bal.setClosing(ob.getAmount());
            bal.setVersion(0L);
            balanceMapper.insert(bal);
        }
        set.setStatus("ACTIVE");
        accountSetMapper.updateById(set);
    }

    @Override
    @Transactional
    public void lock(Long accountSetId) {
        AccountSetPO set = accountSetMapper.selectById(accountSetId);
        if (set == null) throw new BusinessException("ACCOUNT_SET_NOT_FOUND", "账套不存在：" + accountSetId);
        if ("LOCKED".equals(set.getStatus())) return;  // 幂等：已锁定直接返回
        set.setStatus("LOCKED");
        accountSetMapper.updateById(set);
    }
}
