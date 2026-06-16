package com.finlab.accounting.api;

import com.finlab.accounting.api.dto.BankStatementDto;
import com.finlab.common.Money;

import java.util.List;

/** 银行对账：录对账单 + 勾对(未达四分类) + 编银行存款余额调节表(两侧调平)。 */
public interface ReconciliationService {

    /** 录入/导入银行对账单（账套×期间，幂等覆盖），返回 statementId。 */
    Long recordBankStatement(Long accountSetId, BankStatementDto dto);

    /**
     * 银行对账 + 编余额调节表（幂等）：企业银行日记账(出纳收付单 BANK) vs 对账单逐笔勾对，
     * 未达账项按四类分类，两侧调节至相等。结果与未达账项落库留痕。
     */
    BankReconciliationView reconcile(Long accountSetId, String period);

    record OutstandingRow(String type, String side, String ref, String direction, Money amount) {}

    record BankReconciliationView(Money companyBalance, Money bankBalance,
                                  Money companyAdjusted, Money bankAdjusted,
                                  boolean balanced, Money difference,
                                  List<OutstandingRow> outstanding) {}
}
