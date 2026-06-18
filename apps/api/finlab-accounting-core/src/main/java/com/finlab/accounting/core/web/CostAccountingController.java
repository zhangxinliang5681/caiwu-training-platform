package com.finlab.accounting.core.web;

import com.finlab.accounting.api.CostAccountingService;
import com.finlab.accounting.api.CostAccountingService.CarryForwardView;
import com.finlab.accounting.api.CostAccountingService.CostResultView;
import com.finlab.accounting.api.CostAccountingService.CostTaskView;
import com.finlab.accounting.api.CostAccountingService.LedgerCollectView;
import com.finlab.accounting.api.CostAccountingService.SubmitResultView;
import com.finlab.accounting.api.dto.CostTaskDto;
import com.finlab.accounting.api.dto.IdResponse;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.Map;

/**
 * 成本核算实训（S6a 品种法）REST 接口：建题 / 标准答案 / 提交判分 / 完工成本结转。
 *
 * <p>认证由 SecurityConfig 默认 {@code /api/**} 须认证覆盖（未改 SecurityConfig，避让并发会话）。
 * 提交/结转幂等键走 {@code Idempotency-Key} 头。
 */
@RestController
@RequestMapping("/api/account-sets/{setId}/cost-tasks")
public class CostAccountingController {

    private final CostAccountingService costService;

    public CostAccountingController(CostAccountingService costService) {
        this.costService = costService;
    }

    /** 建一道成本核算题。 */
    @PostMapping
    public IdResponse create(@PathVariable Long setId, @RequestBody CostTaskDto dto) {
        return new IdResponse(costService.createTask(setId, dto));
    }

    /** 引擎算标准答案（逐环节）——教师复核草稿 / 判分基准 / 交卷后精讲。 */
    @GetMapping("/{taskId}/standard-answer")
    public CostResultView standardAnswer(@PathVariable Long setId, @PathVariable Long taskId) {
        return costService.standardAnswer(taskId);
    }

    /** S11 教学组织：读任务底稿（业务资料，不含答案），供被指派学生在工作区作答。 */
    @GetMapping("/{taskId}")
    public CostTaskView getTask(@PathVariable Long setId, @PathVariable Long taskId) {
        return costService.getCostTask(taskId);
    }

    /** 学生提交作答（键→数值）做确定性逐环节判分。 */
    @PostMapping("/{taskId}/submissions")
    public SubmitResultView submit(@PathVariable Long setId, @PathVariable Long taskId,
                                   @RequestBody Map<String, BigDecimal> answer,
                                   @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return costService.submit(taskId, answer, idempotencyKey);
    }

    /** 完工产品成本结转过账（借 库存商品1405 / 贷 生产成本5001）。 */
    @PostMapping("/{taskId}/carry-forward")
    public CarryForwardView carryForward(@PathVariable Long setId, @PathVariable Long taskId,
                                         @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return costService.carryForward(taskId, idempotencyKey);
    }

    /** S6g 账上取数：从账簿读制造费用(默认5101)/生产成本(默认5001)本期借方发生额（归集额），供建题/作答取数。 */
    @GetMapping("/ledger-collect")
    public LedgerCollectView ledgerCollect(@PathVariable Long setId, @RequestParam String period,
                                           @RequestParam(required = false) String overheadAccount,
                                           @RequestParam(required = false) String productionAccount) {
        return costService.collectFromLedger(setId, period, overheadAccount, productionAccount);
    }
}
