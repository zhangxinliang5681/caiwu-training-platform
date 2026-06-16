package com.finlab.accounting.core.web;

import com.finlab.accounting.api.AccountingService;
import com.finlab.accounting.api.dto.IdResponse;
import com.finlab.accounting.api.dto.VoucherDto;
import com.finlab.accounting.api.dto.VoucherRequest;
import org.springframework.web.bind.annotation.*;

/** 记账（过账）REST 接口。 */
@RestController
@RequestMapping("/api/account-sets/{setId}/vouchers")
public class VoucherController {

    private final AccountingService accountingService;

    public VoucherController(AccountingService accountingService) {
        this.accountingService = accountingService;
    }

    /** 记账过账：账套 id 取自路径。 */
    @PostMapping
    public IdResponse post(@PathVariable Long setId, @RequestBody VoucherRequest req) {
        VoucherDto dto = new VoucherDto(setId, req.voucherWord(), req.voucherNo(),
                req.voucherDate(), req.attachmentCount(), req.entries());
        return new IdResponse(accountingService.postVoucher(dto));
    }
}
