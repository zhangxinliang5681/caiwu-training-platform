package com.finlab.tax.web;

import com.finlab.accounting.api.dto.IdResponse;
import com.finlab.tax.TaxService;
import com.finlab.tax.TaxService.VatPaymentView;
import com.finlab.tax.TaxService.VatResultView;
import com.finlab.tax.TaxService.VatSubmitView;
import com.finlab.tax.TaxService.VatTaskView;
import com.finlab.tax.dto.VatTaskDto;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.Map;

/**
 * 纳税申报实训（S7a 增值税）REST 接口：建题 / 标准答案 / 提交申报判分 / 缴款过账。
 *
 * <p>认证由 SecurityConfig 默认 {@code /api/**} 须认证覆盖（未改 SecurityConfig，避让并发会话）。
 * 提交/缴款幂等键走 {@code Idempotency-Key} 头。
 */
@RestController
@RequestMapping("/api/account-sets/{setId}/vat-tasks")
public class TaxController {

    private final TaxService taxService;

    public TaxController(TaxService taxService) {
        this.taxService = taxService;
    }

    /** 建一道增值税申报题。 */
    @PostMapping
    public IdResponse create(@PathVariable Long setId, @RequestBody VatTaskDto dto) {
        return new IdResponse(taxService.createVatTask(setId, dto));
    }

    /** 引擎算标准答案（逐环节）——教师复核草稿 / 判分基准 / 交卷后精讲。 */
    @GetMapping("/{taskId}/standard-answer")
    public VatResultView standardAnswer(@PathVariable Long setId, @PathVariable Long taskId) {
        return taxService.standardAnswer(taskId);
    }

    /** S11 教学组织：读任务底稿（业务资料，不含答案），供被指派学生在工作区作答。 */
    @GetMapping("/{taskId}")
    public VatTaskView getTask(@PathVariable Long setId, @PathVariable Long taskId) {
        return taxService.getVatTask(taskId);
    }

    /** 学生提交申报作答（键→数值）做确定性逐环节判分。 */
    @PostMapping("/{taskId}/submissions")
    public VatSubmitView submit(@PathVariable Long setId, @PathVariable Long taskId,
                                @RequestBody Map<String, BigDecimal> answer,
                                @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return taxService.submit(taskId, answer, idempotencyKey);
    }

    /** 缴款过账（借 2221 应交税费 / 贷 1002 银行存款，挂 C06 现金流量项目）。应纳税额=0 不缴款。 */
    @PostMapping("/{taskId}/payment")
    public VatPaymentView pay(@PathVariable Long setId, @PathVariable Long taskId,
                              @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return taxService.payTax(taskId, idempotencyKey);
    }
}
