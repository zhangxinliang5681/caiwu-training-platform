package com.finlab.assignment;

import com.finlab.assignment.AssignmentService.StartView;
import com.finlab.assignment.AssignmentService.StudentAssignmentView;
import com.finlab.common.CurrentContext;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * S11 学生域作业:本人指派列表 + 开始作答(建账套+建域任务)。
 *
 * <p>挂 {@code /api/assignments}(仅认证);studentId 由 {@link CurrentContext#requireUserId()} 取当前登录用户(堵越权,承 ADR-005)。
 * 开始后学生在既有域工作区(如 TaxWorkspace)对返回的账套/任务作答判分,得分由教师看板/本列表读各域引擎实时并轨。
 */
@RestController
@RequestMapping("/api/assignments")
public class AssignmentStudentController {

    private final AssignmentService assignmentService;

    public AssignmentStudentController(AssignmentService assignmentService) {
        this.assignmentService = assignmentService;
    }

    @GetMapping
    public List<StudentAssignmentView> mine() {
        return assignmentService.listStudentAssignments(CurrentContext.requireUserId());
    }

    /** 开始/继续作答,返回 { assignmentId, accountSetId, domainTaskId }。 */
    @PostMapping("/{assignmentId}/start")
    public StartView start(@PathVariable Long assignmentId) {
        return assignmentService.startAssignment(assignmentId, CurrentContext.requireUserId());
    }
}
