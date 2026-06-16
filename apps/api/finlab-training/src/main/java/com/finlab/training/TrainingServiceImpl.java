package com.finlab.training;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.finlab.accounting.api.AccountSetService;
import com.finlab.common.BusinessException;
import com.finlab.common.CurrentContext;
import com.finlab.grading.GradingService;
import com.finlab.grading.dto.GradeRequest;
import com.finlab.grading.dto.GradingResultView;
import com.finlab.training.dto.PublishTaskRequest;
import com.finlab.training.dto.StudentTaskView;
import com.finlab.training.dto.SubmissionView;
import com.finlab.training.dto.TrainingTaskView;
import com.finlab.training.infra.StudentTaskMapper;
import com.finlab.training.infra.StudentTaskPO;
import com.finlab.training.infra.TrainingTaskMapper;
import com.finlab.training.infra.TrainingTaskPO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** 实训任务实现。开始作答复用 AccountSetService 建账，把核算引擎接入实训闭环。 */
@Service
public class TrainingServiceImpl implements TrainingService {

    private final TrainingTaskMapper taskMapper;
    private final StudentTaskMapper studentTaskMapper;
    private final AccountSetService accountSetService;
    private final GradingService gradingService;

    public TrainingServiceImpl(TrainingTaskMapper taskMapper, StudentTaskMapper studentTaskMapper,
                               AccountSetService accountSetService, GradingService gradingService) {
        this.taskMapper = taskMapper;
        this.studentTaskMapper = studentTaskMapper;
        this.accountSetService = accountSetService;
        this.gradingService = gradingService;
    }

    @Override
    @Transactional
    public Long publishTask(PublishTaskRequest req) {
        TrainingTaskPO t = new TrainingTaskPO();
        t.setTenantId(CurrentContext.tenantId());
        t.setTitle(req.title());
        t.setIndustry(req.industry());
        t.setDifficulty(req.difficulty());
        t.setPeriod(req.period());
        t.setMode(req.mode() == null ? "PRACTICE" : req.mode());
        t.setSource("TEACHER");
        t.setStatus("PUBLISHED");
        t.setCreatedAt(LocalDateTime.now());
        taskMapper.insert(t);
        return t.getId();
    }

    @Override
    public List<TrainingTaskView> listTasks() {
        return taskMapper.selectList(Wrappers.<TrainingTaskPO>lambdaQuery()
                        .orderByDesc(TrainingTaskPO::getId)).stream()
                .map(t -> new TrainingTaskView(t.getId(), t.getTitle(), t.getIndustry(), t.getDifficulty(),
                        t.getPeriod(), t.getMode(), t.getSource(), t.getStatus()))
                .toList();
    }

    @Override
    public List<StudentTaskView> listStudentTasks(Long studentId) {
        List<TrainingTaskPO> tasks = taskMapper.selectList(Wrappers.<TrainingTaskPO>lambdaQuery()
                .eq(TrainingTaskPO::getStatus, "PUBLISHED").orderByDesc(TrainingTaskPO::getId));
        Map<Long, StudentTaskPO> mine = studentTaskMapper.selectList(Wrappers.<StudentTaskPO>lambdaQuery()
                        .eq(StudentTaskPO::getStudentId, studentId)).stream()
                .collect(Collectors.toMap(StudentTaskPO::getTaskId, Function.identity(), (a, b) -> a));
        return tasks.stream().map(t -> {
            StudentTaskPO st = mine.get(t.getId());
            return new StudentTaskView(t.getId(), st != null ? st.getId() : null,
                    t.getTitle(), t.getIndustry(), t.getMode(), t.getPeriod(),
                    st != null ? st.getStatus() : "NOT_STARTED",
                    st != null ? st.getAccountSetId() : null,
                    st != null ? st.getScore() : null);
        }).toList();
    }

    @Override
    @Transactional
    public Long startTask(Long taskId, Long studentId) {
        TrainingTaskPO task = taskMapper.selectById(taskId);
        if (task == null) throw new BusinessException("TASK_NOT_FOUND", "实训任务不存在：" + taskId);

        StudentTaskPO st = studentTaskMapper.selectOne(Wrappers.<StudentTaskPO>lambdaQuery()
                .eq(StudentTaskPO::getTaskId, taskId).eq(StudentTaskPO::getStudentId, studentId));
        if (st != null && st.getAccountSetId() != null) {
            return st.getAccountSetId(); // 续做：返回已建账套
        }
        Long setId = accountSetService.createAccountSet(studentId, taskId, task.getIndustry(), task.getPeriod());
        if (st == null) {
            st = new StudentTaskPO();
            st.setTenantId(CurrentContext.tenantId());
            st.setTaskId(taskId);
            st.setStudentId(studentId);
            st.setAccountSetId(setId);
            st.setStatus("IN_PROGRESS");
            st.setStartedAt(LocalDateTime.now());
            st.setVersion(0L);
            studentTaskMapper.insert(st);
        } else {
            st.setAccountSetId(setId);
            st.setStatus("IN_PROGRESS");
            st.setStartedAt(LocalDateTime.now());
            studentTaskMapper.updateById(st);
        }
        return setId;
    }

    @Override
    @Transactional
    public GradingResultView submitTask(Long taskId, Long studentId) {
        StudentTaskPO st = studentTaskMapper.selectOne(Wrappers.<StudentTaskPO>lambdaQuery()
                .eq(StudentTaskPO::getTaskId, taskId).eq(StudentTaskPO::getStudentId, studentId));
        if (st == null || st.getAccountSetId() == null) {
            throw new BusinessException("TASK_NOT_STARTED", "尚未开始作答，无法提交：task=" + taskId);
        }
        TrainingTaskPO task = taskMapper.selectById(taskId);
        if (task == null) throw new BusinessException("TASK_NOT_FOUND", "实训任务不存在：" + taskId);

        st.setStatus("SUBMITTED");
        st.setSubmittedAt(LocalDateTime.now());
        studentTaskMapper.updateById(st);

        // 自动判分：读学生账套期末余额比对标准答案（grading 域，只读账）
        GradingResultView result = gradingService.grade(new GradeRequest(
                CurrentContext.tenantId(), st.getId(), taskId, studentId, st.getAccountSetId(), task.getPeriod()));

        // 回写分数，置 GRADED
        st.setScore(result.score());
        st.setStatus("GRADED");
        studentTaskMapper.updateById(st);
        return result;
    }

    @Override
    public List<SubmissionView> listTaskSubmissions(Long taskId) {
        return studentTaskMapper.selectList(Wrappers.<StudentTaskPO>lambdaQuery()
                        .eq(StudentTaskPO::getTaskId, taskId)
                        .orderByAsc(StudentTaskPO::getStudentId)).stream()
                .map(st -> new SubmissionView(st.getId(), st.getStudentId(), st.getStatus(),
                        st.getScore(), st.getAccountSetId()))
                .toList();
    }

    @Override
    @Transactional
    public GradingResultView reviewScore(Long studentTaskId, int reviewedScore, Long reviewerId, String comment) {
        StudentTaskPO st = studentTaskMapper.selectById(studentTaskId);
        if (st == null) throw new BusinessException("STUDENT_TASK_NOT_FOUND", "学生作答不存在：" + studentTaskId);

        // 复核改分（grading 域：叠加人工分，保留自动分可追溯）
        GradingResultView result = gradingService.review(studentTaskId, reviewedScore, reviewerId, comment);

        // 回写生效分
        st.setScore(result.score());
        studentTaskMapper.updateById(st);
        return result;
    }
}
