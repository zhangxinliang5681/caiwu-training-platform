package com.finlab.tax.web;

import com.finlab.accounting.api.dto.IdResponse;
import com.finlab.tax.SurtaxService;
import com.finlab.tax.SurtaxService.PostingView;
import com.finlab.tax.SurtaxService.SurtaxResultView;
import com.finlab.tax.SurtaxService.SurtaxSubmitView;
import com.finlab.tax.dto.SurtaxTaskDto;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.Map;

/**
 * 纳税申报实训（S7e 附加税费）REST 接口：建题 / 标准答案 / 提交判分 / 计提过账 / 缴款过账。
 *
 * <p>认证由 SecurityConfig 默认 {@code /api/**} 须认证覆盖（未改 SecurityConfig）。提交/过账幂等键走 {@code Idempotency-Key} 头。
 */
@RestController
@RequestMapping("/api/account-sets/{setId}/surtax-tasks")
public class SurtaxController {

    private final SurtaxService surtaxService;

    public SurtaxController(SurtaxService surtaxService) {
        this.surtaxService = surtaxService;
    }

    @PostMapping
    public IdResponse create(@PathVariable Long setId, @RequestBody SurtaxTaskDto dto) {
        return new IdResponse(surtaxService.createSurtaxTask(setId, dto));
    }

    @GetMapping("/{taskId}/standard-answer")
    public SurtaxResultView standardAnswer(@PathVariable Long setId, @PathVariable Long taskId) {
        return surtaxService.standardAnswer(taskId);
    }

    @PostMapping("/{taskId}/submissions")
    public SurtaxSubmitView submit(@PathVariable Long setId, @PathVariable Long taskId,
                                   @RequestBody Map<String, BigDecimal> answer,
                                   @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return surtaxService.submit(taskId, answer, idempotencyKey);
    }

    /** 计提过账（借 6403 税金及附加 / 贷 2221 应交税费）。 */
    @PostMapping("/{taskId}/accrual")
    public PostingView accrue(@PathVariable Long setId, @PathVariable Long taskId,
                              @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return surtaxService.accrue(taskId, idempotencyKey);
    }

    /** 缴款过账（借 2221 / 贷 1002 挂 C06）。 */
    @PostMapping("/{taskId}/payment")
    public PostingView pay(@PathVariable Long setId, @PathVariable Long taskId,
                           @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return surtaxService.payTax(taskId, idempotencyKey);
    }
}
