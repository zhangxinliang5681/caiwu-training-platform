package com.finlab.accounting.core.web;

import com.finlab.accounting.api.ReportingService;
import com.finlab.accounting.api.ReportingService.*;
import org.springframework.web.bind.annotation.*;

/** 账簿与报表查询 REST 接口。 */
@RestController
@RequestMapping("/api/account-sets/{setId}/reports")
public class ReportingController {

    private final ReportingService reportingService;

    public ReportingController(ReportingService reportingService) {
        this.reportingService = reportingService;
    }

    /** 科目余额表（试算平衡）。 */
    @GetMapping("/trial-balance")
    public TrialBalanceView trialBalance(@PathVariable Long setId, @RequestParam String period) {
        return reportingService.trialBalance(setId, period);
    }

    /** 资产负债表。 */
    @GetMapping("/balance-sheet")
    public BalanceSheetView balanceSheet(@PathVariable Long setId, @RequestParam String period) {
        return reportingService.balanceSheet(setId, period);
    }

    /** 利润表。 */
    @GetMapping("/income-statement")
    public IncomeStatementView incomeStatement(@PathVariable Long setId, @RequestParam String period) {
        return reportingService.incomeStatement(setId, period);
    }

    /** 明细账。 */
    @GetMapping("/subsidiary-ledger")
    public SubsidiaryLedgerView subsidiaryLedger(@PathVariable Long setId,
                                                 @RequestParam String period,
                                                 @RequestParam String accountCode) {
        return reportingService.subsidiaryLedger(setId, period, accountCode);
    }

    /** 辅助核算余额（按辅助项分解）。 */
    @GetMapping("/auxiliary-balances")
    public AuxiliaryBalanceView auxiliaryBalances(@PathVariable Long setId,
                                                  @RequestParam String period,
                                                  @RequestParam String accountCode) {
        return reportingService.auxiliaryBalances(setId, period, accountCode);
    }

    /** 现金流量表（直接法）。 */
    @GetMapping("/cash-flow-statement")
    public CashFlowStatementView cashFlowStatement(@PathVariable Long setId, @RequestParam String period) {
        return reportingService.cashFlowStatement(setId, period);
    }
}
