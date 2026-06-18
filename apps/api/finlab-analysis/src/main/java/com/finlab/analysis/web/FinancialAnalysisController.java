package com.finlab.analysis.web;

import com.finlab.analysis.FinancialAnalysisService;
import com.finlab.analysis.FinancialAnalysisService.AnalysisResultView;
import com.finlab.analysis.FinancialAnalysisService.AnalysisSubmitView;
import com.finlab.analysis.FinancialAnalysisService.PrefillView;
import com.finlab.analysis.dto.FinancialAnalysisTaskDto;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.Map;

/**
 * 财务分析实训（S8a）REST 接口：建题 / 标准答案 / 提交比率判分。
 *
 * <p>认证由 SecurityConfig 默认 {@code /api/**} 须认证覆盖（未改 SecurityConfig）。提交幂等键走 {@code Idempotency-Key} 头。
 */
@RestController
@RequestMapping("/api/account-sets/{setId}/analysis-tasks")
public class FinancialAnalysisController {

    private final FinancialAnalysisService analysisService;

    public FinancialAnalysisController(FinancialAnalysisService analysisService) {
        this.analysisService = analysisService;
    }

    @PostMapping
    public IdResponse create(@PathVariable Long setId, @RequestBody FinancialAnalysisTaskDto dto) {
        return new IdResponse(analysisService.createAnalysisTask(setId, dto));
    }

    @GetMapping("/{taskId}/standard-answer")
    public AnalysisResultView standardAnswer(@PathVariable Long setId, @PathVariable Long taskId) {
        return analysisService.standardAnswer(taskId);
    }

    /** S8a-2 账上取数：从本账套报表归集报表项预填建题表单（只读）。 */
    @GetMapping("/prefill")
    public PrefillView prefill(@PathVariable Long setId, @RequestParam String period) {
        return analysisService.prefillFromBooks(setId, period);
    }

    @PostMapping("/{taskId}/submissions")
    public AnalysisSubmitView submit(@PathVariable Long setId, @PathVariable Long taskId,
                                     @RequestBody Map<String, BigDecimal> answer,
                                     @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return analysisService.submit(taskId, answer, idempotencyKey);
    }

    /** 建题返回体（finlab-analysis 不依赖 accounting-api，故本域自带轻量 id 响应）。 */
    public record IdResponse(Long id) {}
}
