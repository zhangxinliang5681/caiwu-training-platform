package com.finlab.accounting.core.web;

import com.finlab.accounting.api.CostAccountingService;
import com.finlab.accounting.api.CostAccountingService.CostResultView;
import com.finlab.accounting.api.CostAccountingService.StepResultView;
import com.finlab.accounting.api.dto.CostTaskDto;
import com.finlab.accounting.api.dto.StepTaskDto;
import org.springframework.web.bind.annotation.*;

/**
 * 教师成本核算出题（标准答案引擎预览）REST 接口。
 *
 * <p>挂在 {@code /api/teaching/**} 命名空间下——由 SecurityConfig 整段 ROLE_TEACHER 门控（教师专属，未改 SecurityConfig）。
 * 预览为<b>纯计算</b>：按教师录入的题目参数实时算标准答案，不建账、不落库，供出题时即时校验与复核（标准答案引擎算 + 教师可改）。
 */
@RestController
@RequestMapping("/api/teaching/cost-authoring")
public class CostAuthoringController {

    private final CostAccountingService costService;

    public CostAuthoringController(CostAccountingService costService) {
        this.costService = costService;
    }

    /** 品种/分批法：按题目参数算标准答案预览（分配率/各产品成本计算单/结转合计/逐环节标准值）。 */
    @PostMapping("/preview-variety")
    public CostResultView previewVariety(@RequestBody CostTaskDto dto) {
        return costService.previewStandardAnswer(dto);
    }

    /** 分步法：按步骤参数算逐步结转标准答案预览（各步明细 + 产成品总成本/单位成本 + 逐环节标准值）。 */
    @PostMapping("/preview-step")
    public StepResultView previewStep(@RequestBody StepTaskDto dto) {
        return costService.previewStepStandardAnswer(dto);
    }
}
