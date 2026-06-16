package com.finlab.accounting.core.web;

import com.finlab.accounting.api.AccountSetService;
import com.finlab.accounting.api.dto.AccountSetView;
import com.finlab.accounting.api.dto.AccountView;
import com.finlab.accounting.api.dto.BalancedResponse;
import com.finlab.accounting.api.dto.CreateAccountSetRequest;
import com.finlab.accounting.api.dto.IdResponse;
import com.finlab.accounting.api.dto.OpeningBalanceRequest;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** 建账与期初 REST 接口。 */
@RestController
@RequestMapping("/api/account-sets")
public class AccountSetController {

    private final AccountSetService accountSetService;

    public AccountSetController(AccountSetService accountSetService) {
        this.accountSetService = accountSetService;
    }

    /** 建账。 */
    @PostMapping
    public IdResponse create(@RequestBody CreateAccountSetRequest req) {
        return new IdResponse(accountSetService.createAccountSet(
                req.studentId(), req.caseId(), req.industry(), req.period()));
    }

    /** 账套列表。 */
    @GetMapping
    public List<AccountSetView> list() {
        return accountSetService.listAccountSets();
    }

    /** 账套内科目列表（F7 科目参照）。 */
    @GetMapping("/{id}/accounts")
    public List<AccountView> accounts(@PathVariable Long id) {
        return accountSetService.listAccounts(id);
    }

    /** 录入/更新期初余额。 */
    @PostMapping("/{id}/opening-balances")
    public void setOpeningBalance(@PathVariable Long id, @RequestBody OpeningBalanceRequest req) {
        accountSetService.setOpeningBalance(id, req.accountCode(), req.direction(), req.amount());
    }

    /** 期初试算平衡查询。 */
    @GetMapping("/{id}/opening-balanced")
    public BalancedResponse openingBalanced(@PathVariable Long id) {
        return new BalancedResponse(accountSetService.isOpeningBalanced(id));
    }

    /** 激活账套。 */
    @PostMapping("/{id}/activate")
    public void activate(@PathVariable Long id) {
        accountSetService.activate(id);
    }
}
