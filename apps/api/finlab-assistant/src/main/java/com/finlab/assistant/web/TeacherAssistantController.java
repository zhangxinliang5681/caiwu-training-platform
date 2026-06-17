package com.finlab.assistant.web;

import com.finlab.assistant.TeacherAssistantService;
import com.finlab.assistant.dto.DraftRequest;
import com.finlab.assistant.dto.StandardAnswerDraft;
import com.finlab.assistant.dto.TextReply;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 教师助手 REST（S10b）。仅教师可用（业务层 {@code requireTeacher} 裁决，不靠路径 RBAC）。
 * 全部只读：草稿/分析/评语都不写判分库（草稿由前端校对后另调 /api/grading/.../standard 保存）。
 */
@RestController
@RequestMapping("/api/assistant/teacher")
public class TeacherAssistantController {

    private final TeacherAssistantService service;

    public TeacherAssistantController(TeacherAssistantService service) {
        this.service = service;
    }

    /** AI 生成标准答案草稿（建议值 + 理由，教师校对后保存才生效）。 */
    @PostMapping("/standard-draft")
    public StandardAnswerDraft draft(@RequestBody DraftRequest req) {
        return service.draftStandardAnswer(req.businessDescription(), req.industry());
    }

    /** AI 学情分析（基于任务成绩统计，纯参考）。 */
    @GetMapping("/tasks/{taskId}/analysis")
    public TextReply analysis(@PathVariable Long taskId) {
        return new TextReply(service.analyzeClass(taskId));
    }

    /** AI 评语建议（基于某学生判分结果，纯参考）。 */
    @GetMapping("/student-tasks/{studentTaskId}/comment")
    public TextReply comment(@PathVariable Long studentTaskId) {
        return new TextReply(service.suggestComment(studentTaskId));
    }
}
