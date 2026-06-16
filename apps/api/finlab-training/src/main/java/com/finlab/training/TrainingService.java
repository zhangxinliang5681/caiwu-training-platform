package com.finlab.training;

import com.finlab.grading.dto.GradingResultView;
import com.finlab.training.dto.PublishTaskRequest;
import com.finlab.training.dto.StudentTaskView;
import com.finlab.training.dto.SubmissionView;
import com.finlab.training.dto.TrainingTaskView;

import java.util.List;

/** 实训任务：教师发布/查看，学生查看与开始作答（开始即按任务建账），提交即自动判分。 */
public interface TrainingService {

    /** 教师发布实训任务，返回任务 id。 */
    Long publishTask(PublishTaskRequest req);

    /** 任务列表（教师端）。 */
    List<TrainingTaskView> listTasks();

    /** 学生可见任务 + 本人作答进度。 */
    List<StudentTaskView> listStudentTasks(Long studentId);

    /** 学生开始/继续作答：按任务行业/期间建账并关联，返回账套 id。 */
    Long startTask(Long taskId, Long studentId);

    /** 学生提交作答：置 SUBMITTED → 自动判分 → 回写分数置 GRADED，返回判分结果。幂等：可重复提交重判。 */
    GradingResultView submitTask(Long taskId, Long studentId);

    /** 教师：某任务下全班学生作答列表（批改看板）。 */
    List<SubmissionView> listTaskSubmissions(Long taskId);

    /** 教师人工复核改分：叠加人工分→回写 student_task 生效分，返回结果。 */
    GradingResultView reviewScore(Long studentTaskId, int reviewedScore, Long reviewerId, String comment);
}
