package com.finlab.accounting.core.web;

import com.finlab.accounting.api.CostAccountingService;
import com.finlab.accounting.api.CostAccountingService.AuxResultView;
import com.finlab.accounting.api.CostAccountingService.SubmitResultView;
import com.finlab.accounting.api.dto.AuxTaskDto;
import com.finlab.accounting.api.dto.IdResponse;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.Map;

/**
 * 辅助生产费用分配（S6c）REST 接口：建题 / 标准答案 / 提交判分。
 * 认证由 SecurityConfig 默认 {@code /api/**} 须认证覆盖（未改 SecurityConfig）。
 */
@RestController
@RequestMapping("/api/account-sets/{setId}/aux-tasks")
public class AuxAllocationController {

    private final CostAccountingService costService;

    public AuxAllocationController(CostAccountingService costService) {
        this.costService = costService;
    }

    /** 建一道辅助生产费用分配题。 */
    @PostMapping
    public IdResponse create(@PathVariable Long setId, @RequestBody AuxTaskDto dto) {
        return new IdResponse(costService.createAuxTask(setId, dto));
    }

    /** 辅助生产分配标准答案（各辅助→各基本受益单位 + 差异 + 逐项标准值）。 */
    @GetMapping("/{taskId}/standard-answer")
    public AuxResultView standardAnswer(@PathVariable Long setId, @PathVariable Long taskId) {
        return costService.auxStandardAnswer(taskId);
    }

    /** 学生提交辅助生产分配作答判分（键义：ALLOC:辅助:受益、VARIANCE:辅助）。 */
    @PostMapping("/{taskId}/submissions")
    public SubmitResultView submit(@PathVariable Long setId, @PathVariable Long taskId,
                                   @RequestBody Map<String, BigDecimal> answer,
                                   @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return costService.submitAux(taskId, answer, idempotencyKey);
    }
}
