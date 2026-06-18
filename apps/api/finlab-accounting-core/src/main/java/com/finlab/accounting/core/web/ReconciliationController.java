package com.finlab.accounting.core.web;

import com.finlab.accounting.api.ReconciliationService;
import com.finlab.accounting.api.ReconciliationService.BankReconciliationView;
import com.finlab.accounting.api.ReconciliationService.ReconSubmitView;
import com.finlab.accounting.api.dto.BankStatementDto;
import com.finlab.accounting.api.dto.IdResponse;
import org.springframework.web.bind.annotation.*;

/** 银行对账 REST 接口：录/导入对账单 + 对账(勾对/未达四分类/余额调节表)。 */
@RestController
@RequestMapping("/api/account-sets/{setId}/reconciliation")
public class ReconciliationController {

    private final ReconciliationService reconciliationService;

    public ReconciliationController(ReconciliationService reconciliationService) {
        this.reconciliationService = reconciliationService;
    }

    /** 录入/导入银行对账单（账套×期间，幂等覆盖）。 */
    @PostMapping("/bank-statement")
    public IdResponse recordStatement(@PathVariable Long setId, @RequestBody BankStatementDto dto) {
        return new IdResponse(reconciliationService.recordBankStatement(setId, dto));
    }

    /** 银行对账 + 编银行存款余额调节表（幂等）。 */
    @PostMapping("/reconcile")
    public BankReconciliationView reconcile(@PathVariable Long setId, @RequestParam String period) {
        return reconciliationService.reconcile(setId, period);
    }

    /** S11-3 对账判分：按学生录入数据 vs 标准答案确定性比对计分（需先设标准答案，域作业由编排器设）。 */
    @PostMapping("/grade")
    public ReconSubmitView grade(@PathVariable Long setId, @RequestParam String period,
                                 @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return reconciliationService.gradeReconciliation(setId, period, idempotencyKey);
    }
}
