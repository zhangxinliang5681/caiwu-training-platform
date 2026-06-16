package com.finlab.accounting.core.web;

import com.finlab.accounting.api.CashierService;
import com.finlab.accounting.api.CashierService.BookCheckView;
import com.finlab.accounting.api.CashierService.CashierJournalView;
import com.finlab.accounting.api.dto.IdResponse;
import com.finlab.accounting.api.dto.ReceiptPaymentDto;
import org.springframework.web.bind.annotation.*;

/** 出纳 REST 接口：收付单 + 出纳日记账(三栏日清月结) + 账账核对。 */
@RestController
@RequestMapping("/api/account-sets/{setId}/cashier")
public class CashierController {

    private final CashierService cashierService;

    public CashierController(CashierService cashierService) {
        this.cashierService = cashierService;
    }

    /** 记一笔出纳收付单（现金/银行，收/付）。 */
    @PostMapping("/receipt-payments")
    public IdResponse record(@PathVariable Long setId, @RequestParam String period, @RequestBody ReceiptPaymentDto dto) {
        return new IdResponse(cashierService.recordReceiptPayment(setId, period, dto));
    }

    /** 出纳日记账（三栏日清月结）。kind：CASH/BANK。 */
    @GetMapping("/journal")
    public CashierJournalView journal(@PathVariable Long setId, @RequestParam String period, @RequestParam String kind) {
        return cashierService.cashierJournal(setId, period, kind);
    }

    /** 账账核对：出纳银行日记账期末 vs 总账银行存款(1002)期末。 */
    @GetMapping("/bank-book-check")
    public BookCheckView bankBookCheck(@PathVariable Long setId, @RequestParam String period) {
        return cashierService.bankBookCheck(setId, period);
    }
}
