package com.finlab.capstone;

import com.finlab.capstone.CapstoneService.CapstoneCaseDetailView;
import com.finlab.capstone.CapstoneService.CapstoneCaseView;
import com.finlab.capstone.CapstoneService.CompositeScoreView;
import com.finlab.capstone.CapstoneService.PublishView;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * S8b 分行业综合案例 REST 接口：案例库浏览 + 业务事件清单 + 发布会计环节 + 综合成绩。
 *
 * <p>认证由 SecurityConfig 默认 {@code /api/**} 须认证覆盖（未改 SecurityConfig）。
 */
@RestController
@RequestMapping("/api/capstone")
public class CapstoneController {

    private final CapstoneService capstoneService;

    public CapstoneController(CapstoneService capstoneService) {
        this.capstoneService = capstoneService;
    }

    @GetMapping("/cases")
    public List<CapstoneCaseView> listCases() {
        return capstoneService.listCases();
    }

    @GetMapping("/cases/{caseId}")
    public CapstoneCaseDetailView caseDetail(@PathVariable Long caseId) {
        return capstoneService.caseDetail(caseId);
    }

    /** 发布综合案例会计环节为实训任务，返回 { caseId, accountingTaskId }。 */
    @PostMapping("/cases/{caseId}/publish")
    public PublishView publish(@PathVariable Long caseId) {
        return capstoneService.publish(caseId);
    }

    /** 综合成绩（S8b-2 三域联动）：会计=studentTaskId 判分分；税/分析按 accountSetId+案例期间服务端读取最新分，按已完成环节权重归一。 */
    @GetMapping("/cases/{caseId}/submissions/{studentTaskId}/score")
    public CompositeScoreView score(@PathVariable Long caseId, @PathVariable Long studentTaskId,
                                    @RequestParam(required = false) Long accountSetId) {
        return capstoneService.compositeScore(caseId, studentTaskId, accountSetId);
    }
}
