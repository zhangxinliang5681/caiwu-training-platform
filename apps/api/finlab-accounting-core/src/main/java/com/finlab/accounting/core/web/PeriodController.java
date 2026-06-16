package com.finlab.accounting.core.web;

import com.finlab.accounting.api.PeriodService;
import com.finlab.accounting.api.dto.IdResponse;
import org.springframework.web.bind.annotation.*;

/** 期末处理 REST 接口：结转损益 / 结账 / 反结账。 */
@RestController
@RequestMapping("/api/account-sets/{setId}")
public class PeriodController {

    private final PeriodService periodService;

    public PeriodController(PeriodService periodService) {
        this.periodService = periodService;
    }

    /** 结转损益（返回结转凭证 id）。 */
    @PostMapping("/carry-forward")
    public IdResponse carryForward(@PathVariable Long setId, @RequestParam String period) {
        return new IdResponse(periodService.carryForwardProfit(setId, period));
    }

    /** 结账。 */
    @PostMapping("/close")
    public void close(@PathVariable Long setId, @RequestParam String period) {
        periodService.closePeriod(setId, period);
    }

    /** 反结账。 */
    @PostMapping("/reopen")
    public void reopen(@PathVariable Long setId, @RequestParam String period) {
        periodService.reopenPeriod(setId, period);
    }
}
