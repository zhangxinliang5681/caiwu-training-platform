package com.finlab.teaching.web;

import com.finlab.accounting.api.dto.IdResponse;
import com.finlab.teaching.TeachingService;
import com.finlab.teaching.dto.CaseView;
import com.finlab.teaching.dto.CreateCaseRequest;
import com.finlab.teaching.dto.ProgressRow;
import com.finlab.teaching.dto.TaskStatsView;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** 教师端 REST：题库/案例库、发布、进度看板、成绩统计。整段仅 ROLE_TEACHER（见 SecurityConfig）。 */
@RestController
@RequestMapping("/api/teaching")
public class TeachingController {

    private final TeachingService teachingService;

    public TeachingController(TeachingService teachingService) {
        this.teachingService = teachingService;
    }

    /** 案例库列表。 */
    @GetMapping("/cases")
    public List<CaseView> cases() {
        return teachingService.listCases();
    }

    /** 新建案例。 */
    @PostMapping("/cases")
    public IdResponse createCase(@RequestBody CreateCaseRequest req) {
        return new IdResponse(teachingService.createCase(req));
    }

    /** 把案例发布为实训任务，返回新任务 id。 */
    @PostMapping("/cases/{caseId}/publish")
    public IdResponse publish(@PathVariable Long caseId) {
        return new IdResponse(teachingService.publishCase(caseId));
    }

    /** 进度看板。 */
    @GetMapping("/progress")
    public List<ProgressRow> progress() {
        return teachingService.progress();
    }

    /** 单任务成绩统计。 */
    @GetMapping("/tasks/{taskId}/stats")
    public TaskStatsView stats(@PathVariable Long taskId) {
        return teachingService.taskStats(taskId);
    }
}
