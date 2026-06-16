package com.finlab.accounting.core.domain;

import com.finlab.accounting.core.domain.OutstandingType.Side;

import java.util.ArrayList;
import java.util.List;

/**
 * 银行对账（S5a 白盒）：企业银行日记账 vs 银行对账单 逐笔勾对，未达者按四类分类。
 * <p>勾对口径：<b>收付方向一致 + 金额相等</b> 视为已达（一笔企业行至多配一笔对账单行）；
 * 剩余未配对者，企业侧 → {@code COMPANY_*}、银行侧 → {@code BANK_*}（见 {@link OutstandingType#classify}）。
 * <p>本算法产出的是「自动对账/标准答案」的确定性结果：考核模式下学生手工勾对，其结果与此比对判分。
 */
public final class BankReconciliation {
    private BankReconciliation() {}

    public static ReconciliationResult reconcile(List<ReconciliationEntry> companyJournal,
                                                 List<ReconciliationEntry> bankStatement) {
        List<ReconciliationResult.MatchedPair> matched = new ArrayList<>();
        List<OutstandingItem> outstanding = new ArrayList<>();
        boolean[] bankUsed = new boolean[bankStatement.size()];

        for (ReconciliationEntry c : companyJournal) {
            int hit = -1;
            for (int j = 0; j < bankStatement.size(); j++) {
                if (bankUsed[j]) continue;
                ReconciliationEntry b = bankStatement.get(j);
                if (b.direction() == c.direction() && b.amount().equalsAmount(c.amount())) { hit = j; break; }
            }
            if (hit >= 0) {
                bankUsed[hit] = true;
                matched.add(new ReconciliationResult.MatchedPair(c, bankStatement.get(hit)));
            } else {
                outstanding.add(new OutstandingItem(OutstandingType.classify(Side.COMPANY, c.direction()), c));
            }
        }
        for (int j = 0; j < bankStatement.size(); j++) {
            if (bankUsed[j]) continue;
            ReconciliationEntry b = bankStatement.get(j);
            outstanding.add(new OutstandingItem(OutstandingType.classify(Side.BANK, b.direction()), b));
        }
        return new ReconciliationResult(List.copyOf(matched), List.copyOf(outstanding));
    }
}
