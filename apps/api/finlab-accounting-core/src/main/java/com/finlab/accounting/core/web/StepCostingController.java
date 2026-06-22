package com.finlab.accounting.core.web;

import com.finlab.accounting.api.CostAccountingService;
import com.finlab.accounting.api.CostAccountingService.ParallelResultView;
import com.finlab.accounting.api.CostAccountingService.StepResultView;
import com.finlab.accounting.api.CostAccountingService.SubmitResultView;
import com.finlab.accounting.api.dto.IdResponse;
import com.finlab.accounting.api.dto.StepTaskDto;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.Map;

/**
 * 分步法成本核算（S6f，逐步结转法）REST 接口：建题 / 标准答案 / 提交判分。
 * 认证由 SecurityConfig 默认 {@code /api/**} 须认证覆盖（未改 SecurityConfig）。
 */
@RestController
@RequestMapping("/api/account-sets/{setId}/step-tasks")
public class StepCostingController {

    private final CostAccountingService costService;

    public StepCostingController(CostAccountingService costService) {
        this.costService = costService;
    }

    /** 建一道分步法成本核算题。 */
    @PostMapping
    public IdResponse create(@PathVariable Long setId, @RequestBody StepTaskDto dto) {
        return new IdResponse(costService.createStepTask(setId, dto));
    }

    /** 分步法（逐步结转法）标准答案（逐步明细 + 产成品总成本/单位成本 + 逐环节标准值）。 */
    @GetMapping("/{taskId}/standard-answer")
    public StepResultView standardAnswer(@PathVariable Long setId, @PathVariable Long taskId) {
        return costService.stepStandardAnswer(taskId);
    }

    /** S6h 平行结转分步法标准答案（各步计入产成品份额 + 留存广义在产品 + 产成品总成本/单位成本 + 逐环节标准值）。 */
    @GetMapping("/{taskId}/parallel-standard-answer")
    public ParallelResultView parallelStandardAnswer(@PathVariable Long setId, @PathVariable Long taskId) {
        return costService.parallelStepStandardAnswer(taskId);
    }

    /** 学生提交分步法作答判分（键义：TRANSFER:步、FINISHED:步、WIP:步、UNIT:步、FINISHED_GOODS、FINISHED_UNIT）。 */
    @PostMapping("/{taskId}/submissions")
    public SubmitResultView submit(@PathVariable Long setId, @PathVariable Long taskId,
                                   @RequestBody Map<String, BigDecimal> answer,
                                   @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return costService.submitStep(taskId, answer, idempotencyKey);
    }
}
