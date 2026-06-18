package com.finlab.accounting.core;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.finlab.accounting.api.AccountingService;
import com.finlab.accounting.api.dto.VoucherDto;
import com.finlab.accounting.api.dto.VoucherEntryDto;
import com.finlab.accounting.api.event.VoucherPostedEvent;
import com.finlab.accounting.core.domain.CashFlowTagging;
import com.finlab.accounting.core.domain.Voucher;
import com.finlab.accounting.core.infra.*;
import com.finlab.common.BusinessException;
import com.finlab.common.CurrentContext;
import com.finlab.common.DebitCredit;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;

/**
 * 核算引擎实现：记账（过账）。
 * 事务内：校验借贷平衡 → 落凭证头/分录 → 按科目方向增量更新科目余额 → 发布记账完成事件。
 * 任一步失败整笔回滚（白盒模块，红线：不平拒绝、记账幂等/事务、金额 BigDecimal）。
 */
@Service
public class AccountingServiceImpl implements AccountingService {

    private static final BigDecimal Z = BigDecimal.ZERO.setScale(2);

    private final VoucherMapper voucherMapper;
    private final VoucherEntryMapper entryMapper;
    private final AccountMapper accountMapper;
    private final AccountBalanceMapper balanceMapper;
    private final AccountSetMapper accountSetMapper;
    private final AuxiliaryItemMapper auxItemMapper;
    private final AuxiliaryBalanceMapper auxBalanceMapper;
    private final ApplicationEventPublisher events;

    public AccountingServiceImpl(VoucherMapper voucherMapper, VoucherEntryMapper entryMapper,
                                 AccountMapper accountMapper, AccountBalanceMapper balanceMapper,
                                 AccountSetMapper accountSetMapper, AuxiliaryItemMapper auxItemMapper,
                                 AuxiliaryBalanceMapper auxBalanceMapper, ApplicationEventPublisher events) {
        this.voucherMapper = voucherMapper;
        this.entryMapper = entryMapper;
        this.accountMapper = accountMapper;
        this.balanceMapper = balanceMapper;
        this.accountSetMapper = accountSetMapper;
        this.auxItemMapper = auxItemMapper;
        this.auxBalanceMapper = auxBalanceMapper;
        this.events = events;
    }

    @Override
    @Transactional
    public Long postVoucher(VoucherDto dto) {
        // 1. 账套状态校验：已结账期间禁止记账
        AccountSetPO set = accountSetMapper.selectById(dto.accountSetId());
        if (set == null) throw new BusinessException("ACCOUNT_SET_NOT_FOUND", "账套不存在：" + dto.accountSetId());
        if ("CLOSED".equals(set.getStatus())) throw new BusinessException("PERIOD_CLOSED", "期间已结账，禁止记账");
        // 防作弊红线（S9b/ADR-020）：考核提交后账套锁定，拒绝任何记账（含反记账/红冲），防交卷后改凭证刷分
        if ("LOCKED".equals(set.getStatus())) throw new BusinessException("EXAM_TASK_LOCKED", "考核已提交，账套锁定，禁止记账");

        // 2. 借贷平衡校验（红线）
        if (!new Voucher(dto).isBalanced()) {
            throw new BusinessException("VOUCHER_UNBALANCED", "借贷不平衡，拒绝过账");
        }

        // 2b. 现金流量项目强制标注（红线）：触及现金类科目的分录须指定现金流量项目（内部划转豁免）
        List<String> untagged = CashFlowTagging.untaggedCashAccounts(dto.entries().stream()
                .map(e -> new CashFlowTagging.Entry(e.accountCode(), e.cashFlowItemId() != null))
                .toList());
        if (!untagged.isEmpty()) {
            throw new BusinessException("VOUCHER_CASHFLOW_UNTAGGED",
                    "现金类分录须指定现金流量项目：科目 " + String.join("、", untagged));
        }

        String period = YearMonth.from(dto.voucherDate()).toString(); // yyyy-MM

        // 2. 落凭证头
        VoucherPO vp = new VoucherPO();
        vp.setTenantId(CurrentContext.tenantId());
        vp.setAccountSetId(dto.accountSetId());
        vp.setPeriod(period);
        vp.setVoucherWord(dto.voucherWord());
        vp.setVoucherNo(dto.voucherNo());
        vp.setVoucherDate(dto.voucherDate());
        vp.setAttachmentCount(dto.attachmentCount());
        vp.setStatus("POSTED");
        vp.setCreatedAt(LocalDateTime.now());
        voucherMapper.insert(vp);

        // 3. 落分录 + 增量更新余额
        int line = 1;
        for (VoucherEntryDto e : dto.entries()) {
            AccountPO acc = accountMapper.selectOne(Wrappers.<AccountPO>lambdaQuery()
                    .eq(AccountPO::getAccountSetId, dto.accountSetId())
                    .eq(AccountPO::getCode, e.accountCode()));
            if (acc == null) {
                throw new BusinessException("ACCOUNT_NOT_FOUND", "科目不存在：" + e.accountCode());
            }
            BigDecimal debit = e.debitAmount() != null ? e.debitAmount().value() : Z;
            BigDecimal credit = e.creditAmount() != null ? e.creditAmount().value() : Z;

            VoucherEntryPO ep = new VoucherEntryPO();
            ep.setTenantId(CurrentContext.tenantId());
            ep.setAccountSetId(dto.accountSetId());
            ep.setVoucherId(vp.getId());
            ep.setLineNo(line++);
            ep.setSummary(e.summary());
            ep.setAccountId(acc.getId());
            ep.setDebitAmount(debit);
            ep.setCreditAmount(credit);
            ep.setAuxItemId(e.auxItemId());
            ep.setCashFlowItemId(e.cashFlowItemId());
            entryMapper.insert(ep);

            applyToBalance(dto.accountSetId(), period, acc, debit, credit);

            // 辅助核算：分录挂了辅助项则校验并更新辅助余额
            if (e.auxItemId() != null) {
                AuxiliaryItemPO item = auxItemMapper.selectById(e.auxItemId());
                if (item == null || !dto.accountSetId().equals(item.getAccountSetId())) {
                    throw new BusinessException("AUX_ITEM_NOT_FOUND", "辅助核算项不存在：" + e.auxItemId());
                }
                if (acc.getAuxType() != null && !acc.getAuxType().equals(item.getAuxType())) {
                    throw new BusinessException("AUX_TYPE_MISMATCH", "辅助类型不符，科目需：" + acc.getAuxType());
                }
                applyToAuxBalance(dto.accountSetId(), period, acc, e.auxItemId(), debit, credit);
            }
        }

        // 4. 发布领域事件（账簿/报表/判分可监听）
        events.publishEvent(new VoucherPostedEvent(dto.accountSetId(), vp.getId()));
        return vp.getId();
    }

    /** 记账增量更新科目余额，并按科目自然方向重算期末余额。 */
    private void applyToBalance(Long setId, String period, AccountPO acc, BigDecimal debit, BigDecimal credit) {
        AccountBalancePO bal = balanceMapper.selectOne(Wrappers.<AccountBalancePO>lambdaQuery()
                .eq(AccountBalancePO::getAccountSetId, setId)
                .eq(AccountBalancePO::getPeriod, period)
                .eq(AccountBalancePO::getAccountId, acc.getId()));

        boolean isNew = (bal == null);
        if (isNew) {
            bal = new AccountBalancePO();
            bal.setTenantId(CurrentContext.tenantId());
            bal.setAccountSetId(setId);
            bal.setPeriod(period);
            bal.setAccountId(acc.getId());
            bal.setOpening(Z);
            bal.setDebitIncurred(Z);
            bal.setCreditIncurred(Z);
            bal.setVersion(0L);
        }
        bal.setDebitIncurred(bal.getDebitIncurred().add(debit));
        bal.setCreditIncurred(bal.getCreditIncurred().add(credit));

        BigDecimal closing = DebitCredit.DEBIT.name().equals(acc.getDirection())
                ? bal.getOpening().add(bal.getDebitIncurred()).subtract(bal.getCreditIncurred())
                : bal.getOpening().add(bal.getCreditIncurred()).subtract(bal.getDebitIncurred());
        bal.setClosing(closing);

        if (isNew) balanceMapper.insert(bal);
        else balanceMapper.updateById(bal);
    }

    /** 辅助核算增量更新（科目×辅助项），按科目方向重算期末。 */
    private void applyToAuxBalance(Long setId, String period, AccountPO acc, Long auxItemId,
                                  BigDecimal debit, BigDecimal credit) {
        AuxiliaryBalancePO bal = auxBalanceMapper.selectOne(Wrappers.<AuxiliaryBalancePO>lambdaQuery()
                .eq(AuxiliaryBalancePO::getAccountSetId, setId)
                .eq(AuxiliaryBalancePO::getPeriod, period)
                .eq(AuxiliaryBalancePO::getAccountId, acc.getId())
                .eq(AuxiliaryBalancePO::getAuxItemId, auxItemId));
        if (bal == null) {
            bal = new AuxiliaryBalancePO();
            bal.setTenantId(CurrentContext.tenantId());
            bal.setAccountSetId(setId);
            bal.setPeriod(period);
            bal.setAccountId(acc.getId());
            bal.setAuxItemId(auxItemId);
            bal.setOpening(Z);
            bal.setDebitIncurred(debit);
            bal.setCreditIncurred(credit);
            bal.setVersion(0L);
            bal.setClosing(closingOf(acc, Z, debit, credit));
            auxBalanceMapper.insert(bal);
        } else {
            bal.setDebitIncurred(bal.getDebitIncurred().add(debit));
            bal.setCreditIncurred(bal.getCreditIncurred().add(credit));
            bal.setClosing(closingOf(acc, bal.getOpening(), bal.getDebitIncurred(), bal.getCreditIncurred()));
            auxBalanceMapper.updateById(bal);
        }
    }

    /** 按科目自然方向计算期末余额：借方型=期初+借-贷；贷方型=期初+贷-借。 */
    private BigDecimal closingOf(AccountPO acc, BigDecimal opening, BigDecimal debit, BigDecimal credit) {
        return DebitCredit.DEBIT.name().equals(acc.getDirection())
                ? opening.add(debit).subtract(credit)
                : opening.add(credit).subtract(debit);
    }
}
