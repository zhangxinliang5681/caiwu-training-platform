package com.finlab.accounting.api;

import com.finlab.accounting.api.dto.BankStatementDto;
import com.finlab.common.Money;

import java.math.BigDecimal;
import java.util.List;

/** 银行对账：录对账单 + 勾对(未达四分类) + 编银行存款余额调节表(两侧调平) + S5b/S11-3 确定性判分。 */
public interface ReconciliationService {

    /** 录入/导入银行对账单（账套×期间，幂等覆盖），返回 statementId。 */
    Long recordBankStatement(Long accountSetId, BankStatementDto dto);

    /**
     * 银行对账 + 编余额调节表（幂等）：企业银行日记账(出纳收付单 BANK) vs 对账单逐笔勾对，
     * 未达账项按四类分类，两侧调节至相等。结果与未达账项落库留痕。
     */
    BankReconciliationView reconcile(Long accountSetId, String period);

    /** S5b/S11-3：设银行对账标准答案（期望调平+调节后余额+未达账项+权重；账套×期间幂等覆盖）。教师出题/域作业用。 */
    void setReconStandard(Long accountSetId, String period, ReconStandardDto standard);

    /**
     * S5b/S11-3 确定性判分：按学生录入的收付单/对账单算实际对账结果，与标准答案逐项比对计分（白盒 ReconciliationGrading），落库。
     * 红线：确定性、可逐行审、AI 不计分。未设标准答案抛 RECON_STANDARD_NOT_SET。幂等：同账套同 period 同 idempotencyKey 重判返回一致结果。
     */
    ReconSubmitView gradeReconciliation(Long accountSetId, String period, String idempotencyKey);

    /** S11-3：读本账套+期间最新一次对账判分得分（只读），供域作业成绩册并轨。未判返回 null。 */
    BigDecimal latestReconScore(Long accountSetId, String period);

    record OutstandingRow(String type, String side, String ref, String direction, Money amount) {}

    record BankReconciliationView(Money companyBalance, Money bankBalance,
                                  Money companyAdjusted, Money bankAdjusted,
                                  boolean balanced, Money difference,
                                  List<OutstandingRow> outstanding) {}

    /** 标准答案入参。outstanding=标准未达账项(type=OutstandingType 名/amount/weight)。 */
    record ReconStandardDto(boolean expectBalanced, Money expectedAdjusted, int balanceWeight,
                            List<StandardOutstandingDto> outstanding) {}
    record StandardOutstandingDto(String type, Money amount, int weight) {}

    /** 判分明细。status：CORRECT/MISSING/WRONG/EXTRA。 */
    record ReconLineView(String key, int weight, int earned, String status, String message) {}
    record ReconSubmitView(BigDecimal score, int earnedWeight, int totalWeight, List<ReconLineView> lines) {}
}
