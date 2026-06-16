package com.finlab.accounting.core.domain;

import java.util.List;

/** 银行对账结果：已勾对的配对 + 未达账项（已分类）。 */
public record ReconciliationResult(List<MatchedPair> matched, List<OutstandingItem> outstanding) {

    /** 一对已达账项：企业日记账行 ↔ 银行对账单行。 */
    public record MatchedPair(ReconciliationEntry company, ReconciliationEntry bank) {}

    /** 取调节某一方的未达账项（企业方/银行方）。 */
    public List<OutstandingItem> outstandingOn(OutstandingType.Side side) {
        return outstanding.stream().filter(o -> o.type().side() == side).toList();
    }
}
