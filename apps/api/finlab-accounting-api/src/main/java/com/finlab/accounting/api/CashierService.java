package com.finlab.accounting.api;

import com.finlab.accounting.api.dto.ReceiptPaymentDto;
import com.finlab.common.Money;

import java.time.LocalDate;
import java.util.List;

/** 出纳：收付单录入 + 出纳日记账(三栏日清月结) + 账账核对。 */
public interface CashierService {

    /** 记一笔出纳收付单（现金/银行，收/付），返回 id。 */
    Long recordReceiptPayment(Long accountSetId, String period, ReceiptPaymentDto dto);

    /** 出纳日记账（三栏：收入/支出/结余，逐笔出余额）。kind：CASH/BANK。 */
    CashierJournalView cashierJournal(Long accountSetId, String period, String kind);

    /** 账账核对：出纳银行日记账期末 vs 总账银行存款(1002)期末，是否相符。 */
    BookCheckView bankBookCheck(Long accountSetId, String period);

    record JournalRow(LocalDate date, String summary, Money receipt, Money payment, Money balance) {}

    record CashierJournalView(String kind, Money opening, List<JournalRow> rows, Money closing) {}

    record BookCheckView(Money cashierJournalClosing, Money generalLedgerClosing, boolean reconciled) {}
}
