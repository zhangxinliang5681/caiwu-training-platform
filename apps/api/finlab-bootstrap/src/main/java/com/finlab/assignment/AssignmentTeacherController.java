package com.finlab.assignment;

import com.finlab.assignment.AssignmentService.AssignmentView;
import com.finlab.assignment.AssignmentService.GradeRow;
import com.finlab.assignment.AssignmentService.PublishAssignmentRequest;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * S11 教师域作业:发布 / 列表 / 软删 / 批改看板。
 *
 * <p>挂 {@code /api/teaching/**} 命名空间→SecurityConfig 整段 ROLE_TEACHER 门控(未改 SecurityConfig,承 TASK-040/S8b-3 范式)。
 */
@RestController
@RequestMapping("/api/teaching/assignments")
public class AssignmentTeacherController {

    private final AssignmentService assignmentService;

    public AssignmentTeacherController(AssignmentService assignmentService) {
        this.assignmentService = assignmentService;
    }

    @GetMapping
    public List<AssignmentView> list() {
        return assignmentService.listAssignments();
    }

    /** 发布域作业(domain + 域案例参数),返回 { id }。S11-1 仅 TAX。 */
    @PostMapping
    public Map<String, Long> publish(@RequestBody PublishAssignmentRequest req) {
        return Map.of("id", assignmentService.publishAssignment(req));
    }

    @DeleteMapping("/{assignmentId}")
    public Map<String, Boolean> delete(@PathVariable Long assignmentId) {
        assignmentService.deleteAssignment(assignmentId);
        return Map.of("deleted", true);
    }

    /** 批改看板:全班作答 + 各域引擎实时得分(成绩册)。 */
    @GetMapping("/{assignmentId}/submissions")
    public List<GradeRow> submissions(@PathVariable Long assignmentId) {
        return assignmentService.listSubmissions(assignmentId);
    }
}
