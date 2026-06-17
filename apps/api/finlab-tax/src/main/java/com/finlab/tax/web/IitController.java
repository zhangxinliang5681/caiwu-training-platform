package com.finlab.tax.web;

import com.finlab.accounting.api.dto.IdResponse;
import com.finlab.tax.IitService;
import com.finlab.tax.IitService.IitPaymentView;
import com.finlab.tax.IitService.IitResultView;
import com.finlab.tax.IitService.IitSubmitView;
import com.finlab.tax.dto.IitTaskDto;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.Map;

/**
 * 纳税申报实训（S7d 个人所得税·工资薪金）REST 接口：建题 / 标准答案 / 提交申报判分 / 缴款过账。
 *
 * <p>认证由 SecurityConfig 默认 {@code /api/**} 须认证覆盖（未改 SecurityConfig）。提交/缴款幂等键走 {@code Idempotency-Key} 头。
 */
@RestController
@RequestMapping("/api/account-sets/{setId}/iit-tasks")
public class IitController {

    private final IitService iitService;

    public IitController(IitService iitService) {
        this.iitService = iitService;
    }

    @PostMapping
    public IdResponse create(@PathVariable Long setId, @RequestBody IitTaskDto dto) {
        return new IdResponse(iitService.createIitTask(setId, dto));
    }

    @GetMapping("/{taskId}/standard-answer")
    public IitResultView standardAnswer(@PathVariable Long setId, @PathVariable Long taskId) {
        return iitService.standardAnswer(taskId);
    }

    @PostMapping("/{taskId}/submissions")
    public IitSubmitView submit(@PathVariable Long setId, @PathVariable Long taskId,
                                @RequestBody Map<String, BigDecimal> answer,
                                @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return iitService.submit(taskId, answer, idempotencyKey);
    }

    @PostMapping("/{taskId}/payment")
    public IitPaymentView pay(@PathVariable Long setId, @PathVariable Long taskId,
                              @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return iitService.payTax(taskId, idempotencyKey);
    }
}
