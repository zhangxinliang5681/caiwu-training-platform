package com.finlab.accounting.core;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.finlab.accounting.api.CashierService;
import com.finlab.accounting.api.dto.ReceiptPaymentDto;
import com.finlab.accounting.core.domain.AccountBalance;
import com.finlab.accounting.core.domain.ReceiptPayment;
import com.finlab.accounting.core.infra.CashierReceiptPaymentMapper;
import com.finlab.accounting.core.infra.CashierReceiptPaymentPO;
import com.finlab.accounting.core.support.AccountBalanceQuery;
import com.finlab.common.BusinessException;
import com.finlab.common.CurrentContext;
import com.finlab.common.Money;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 出纳实现：收付单录入 + 出纳日记账(三栏日清月结) + 账账核对。
 * 出纳日记账独立账簿（出纳记日记账、会计记总账）；账账核对 = 出纳银行日记账期末 vs 总账 1002 期末。
 * 出纳日记账期初取对应货币资金科目总账期初（BANK→1002，CASH→1001），以期与建账期初一致。
 */
@Service
public class CashierServiceImpl implements CashierService {

    private final CashierReceiptPaymentMapper rpMapper;
    private final AccountBalanceQuery balanceQuery;

    public CashierServiceImpl(CashierReceiptPaymentMapper rpMapper, AccountBalanceQuery balanceQuery) {
        this.rpMapper = rpMapper;
        this.balanceQuery = balanceQuery;
    }

    @Override
    @Transactional
    public Long recordReceiptPayment(Long accountSetId, String period, ReceiptPaymentDto dto) {
        if (dto.amount() == null || dto.amount().isZero() || dto.amount().isNegative())
            throw new BusinessException("CASHIER_AMOUNT_INVALID", "收付金额须为正");
        ReceiptPayment.valueOf(dto.direction());   // 校验方向取值合法
        CashierReceiptPaymentPO po = new CashierReceiptPaymentPO();
        po.setTenantId(CurrentContext.tenantId());
        po.setAccountSetId(accountSetId);
        po.setPeriod(period);
        po.setKind(dto.kind());
        po.setDirection(dto.direction());
        po.setBizDate(dto.date());
        po.setSummary(dto.summary());
        po.setAmount(dto.amount().value());
        po.setCounterparty(dto.counterparty());
        po.setSettleMethod(dto.settleMethod());
        po.setBillNo(dto.billNo());
        po.setCreatedAt(LocalDateTime.now());
        rpMapper.insert(po);
        return po.getId();
    }

    @Override
    public CashierJournalView cashierJournal(Long accountSetId, String period, String kind) {
        Money opening = currencyOpening(accountSetId, period, kind);
        List<JournalRow> rows = new ArrayList<>();
        Money bal = opening;
        for (CashierReceiptPaymentPO p : listReceiptPayments(accountSetId, period, kind)) {
            boolean receipt = ReceiptPayment.RECEIPT.name().equals(p.getDirection());
            Money amt = new Money(p.getAmount());
            bal = receipt ? bal.add(amt) : bal.subtract(amt);
            rows.add(new JournalRow(p.getBizDate(), p.getSummary(),
                    receipt ? amt : Money.ZERO, receipt ? Money.ZERO : amt, bal));
        }
        return new CashierJournalView(kind, opening, rows, bal);
    }

    @Override
    public BookCheckView bankBookCheck(Long accountSetId, String period) {
        Money journalClosing = cashierJournal(accountSetId, period, "BANK").closing();
        Money ledgerClosing = ledgerClosing(accountSetId, period, "1002");
        return new BookCheckView(journalClosing, ledgerClosing, journalClosing.equalsAmount(ledgerClosing));
    }

    private List<CashierReceiptPaymentPO> listReceiptPayments(Long set, String period, String kind) {
        return rpMapper.selectList(Wrappers.<CashierReceiptPaymentPO>lambdaQuery()
                .eq(CashierReceiptPaymentPO::getAccountSetId, set)
                .eq(CashierReceiptPaymentPO::getPeriod, period)
                .eq(CashierReceiptPaymentPO::getKind, kind)
                .orderByAsc(CashierReceiptPaymentPO::getBizDate)
                .orderByAsc(CashierReceiptPaymentPO::getId));
    }

    /** 出纳日记账期初 = 对应货币资金科目总账期初（BANK→1002，CASH→1001）。 */
    private Money currencyOpening(Long set, String period, String kind) {
        String code = "CASH".equals(kind) ? "1001" : "1002";
        return balanceQuery.load(set, period).stream()
                .filter(b -> code.equals(b.account().code()))
                .map(AccountBalance::opening).findFirst().orElse(Money.ZERO);
    }

    private Money ledgerClosing(Long set, String period, String code) {
        return balanceQuery.load(set, period).stream()
                .filter(b -> code.equals(b.account().code()))
                .map(AccountBalance::closing).findFirst().orElse(Money.ZERO);
    }
}
