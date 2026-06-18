package com.finlab.capstone;

import com.finlab.capstone.CapstoneService.CapstoneCaseDetailView;
import com.finlab.capstone.CapstoneService.CapstoneCaseView;
import com.finlab.capstone.CapstoneService.CreateComprehensiveCaseRequest;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * S8b-3 教师综合案例出题：新建（业务事件 + 会计标准答案）/ 列表 / 软删。
 *
 * <p>挂在 {@code /api/teaching/**} 命名空间下——由 SecurityConfig 整段 ROLE_TEACHER 门控（教师专属，未改 SecurityConfig，承
 * ADR-006/TASK-040 CostAuthoringController 范式）。建题前校验会计标准答案试算平衡（不平拒绝，守借贷平衡红线）。
 * 行业无关：industry 为字段（MANUFACTURING/COMMERCE/SERVICE…，受 COA 模板可用性约束）。
 */
@RestController
@RequestMapping("/api/teaching/capstone-authoring")
public class CapstoneAuthoringController {

    private final CapstoneService capstoneService;

    public CapstoneAuthoringController(CapstoneService capstoneService) {
        this.capstoneService = capstoneService;
    }

    /** 教师可见的综合案例列表（本租户，排除已软删）。 */
    @GetMapping("/cases")
    public List<CapstoneCaseView> list() {
        return capstoneService.listCases();
    }

    /** 案例详情 + 业务事件清单（供编辑前回显）。 */
    @GetMapping("/cases/{caseId}")
    public CapstoneCaseDetailView detail(@PathVariable Long caseId) {
        return capstoneService.caseDetail(caseId);
    }

    /** 新建综合案例（业务事件 + 会计标准答案 + 各环节权重），返回 { id }。标答试算不平衡 → CAPSTONE_STANDARD_UNBALANCED。 */
    @PostMapping("/cases")
    public Map<String, Long> create(@RequestBody CreateComprehensiveCaseRequest req) {
        return Map.of("id", capstoneService.createComprehensiveCase(req));
    }

    /** 软删综合案例（底层 teaching 案例保留可追溯）。 */
    @DeleteMapping("/cases/{caseId}")
    public Map<String, Boolean> delete(@PathVariable Long caseId) {
        capstoneService.deleteCase(caseId);
        return Map.of("deleted", true);
    }
}
