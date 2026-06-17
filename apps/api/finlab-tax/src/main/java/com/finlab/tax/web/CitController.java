package com.finlab.tax.web;

import com.finlab.accounting.api.dto.IdResponse;
import com.finlab.tax.CitService;
import com.finlab.tax.CitService.CitPaymentView;
import com.finlab.tax.CitService.CitResultView;
import com.finlab.tax.CitService.CitSubmitView;
import com.finlab.tax.dto.CitTaskDto;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.Map;

/**
 * 纳税申报实训（S7c 企业所得税）REST 接口：建题 / 标准答案 / 提交申报判分 / 缴款过账。
 *
 * <p>认证由 SecurityConfig 默认 {@code /api/**} 须认证覆盖（未改 SecurityConfig）。提交/缴款幂等键走 {@code Idempotency-Key} 头。
 */
@RestController
@RequestMapping("/api/account-sets/{setId}/cit-tasks")
public class CitController {

    private final CitService citService;

    public CitController(CitService citService) {
        this.citService = citService;
    }

    @PostMapping
    public IdResponse create(@PathVariable Long setId, @RequestBody CitTaskDto dto) {
        return new IdResponse(citService.createCitTask(setId, dto));
    }

    @GetMapping("/{taskId}/standard-answer")
    public CitResultView standardAnswer(@PathVariable Long setId, @PathVariable Long taskId) {
        return citService.standardAnswer(taskId);
    }

    @PostMapping("/{taskId}/submissions")
    public CitSubmitView submit(@PathVariable Long setId, @PathVariable Long taskId,
                                @RequestBody Map<String, BigDecimal> answer,
                                @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return citService.submit(taskId, answer, idempotencyKey);
    }

    @PostMapping("/{taskId}/payment")
    public CitPaymentView pay(@PathVariable Long setId, @PathVariable Long taskId,
                              @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return citService.payTax(taskId, idempotencyKey);
    }
}
