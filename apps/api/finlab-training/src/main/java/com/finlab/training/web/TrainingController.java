package com.finlab.training.web;

import com.finlab.accounting.api.dto.IdResponse;
import com.finlab.common.CurrentContext;
import com.finlab.grading.dto.GradingResultView;
import com.finlab.training.TrainingService;
import com.finlab.training.dto.PublishTaskRequest;
import com.finlab.training.dto.ReviewScoreRequest;
import com.finlab.training.dto.StudentTaskView;
import com.finlab.training.dto.SubmissionView;
import com.finlab.training.dto.TrainingTaskView;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** 实训任务 REST。 */
@RestController
@RequestMapping("/api/training")
public class TrainingController {

    private final TrainingService trainingService;

    public TrainingController(TrainingService trainingService) {
        this.trainingService = trainingService;
    }

    /** 教师发布任务。 */
    @PostMapping("/tasks")
    public IdResponse publish(@RequestBody PublishTaskRequest req) {
        return new IdResponse(trainingService.publishTask(req));
    }

    /** 任务列表（教师端）。 */
    @GetMapping("/tasks")
    public List<TrainingTaskView> tasks() {
        return trainingService.listTasks();
    }

    /** 学生可见任务 + 进度（当前登录学生）。 */
    @GetMapping("/student-tasks")
    public List<StudentTaskView> studentTasks() {
        return trainingService.listStudentTasks(CurrentContext.requireUserId());
    }

    /** 学生开始/继续作答（当前登录学生），返回账套 id。 */
    @PostMapping("/tasks/{taskId}/start")
    public IdResponse start(@PathVariable Long taskId) {
        return new IdResponse(trainingService.startTask(taskId, CurrentContext.requireUserId()));
    }

    /** 学生提交作答（当前登录学生），触发自动判分，返回成绩与逐科目结果。 */
    @PostMapping("/tasks/{taskId}/submit")
    public GradingResultView submit(@PathVariable Long taskId) {
        return trainingService.submitTask(taskId, CurrentContext.requireUserId());
    }

    /** 教师：某任务全班作答列表（批改看板）。 */
    @GetMapping("/tasks/{taskId}/submissions")
    public List<SubmissionView> submissions(@PathVariable Long taskId) {
        return trainingService.listTaskSubmissions(taskId);
    }

    /** 教师人工复核改分（复核人取自当前登录教师），返回生效结果。 */
    @PostMapping("/student-tasks/{studentTaskId}/review")
    public GradingResultView review(@PathVariable Long studentTaskId, @RequestBody ReviewScoreRequest req) {
        return trainingService.reviewScore(studentTaskId, req.reviewedScore(), CurrentContext.requireUserId(), req.comment());
    }
}
