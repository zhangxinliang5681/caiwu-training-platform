package com.finlab.accounting.core.domain;

import com.finlab.common.Money;

/** 一笔未达账项：四类之一 + 来源记录。 */
public record OutstandingItem(OutstandingType type, ReconciliationEntry source) {
    public OutstandingItem {
        if (type == null) throw new IllegalArgumentException("未达账项须有类别");
        if (source == null) throw new IllegalArgumentException("未达账项须有来源记录");
    }
    public Money amount() { return source.amount(); }
}
