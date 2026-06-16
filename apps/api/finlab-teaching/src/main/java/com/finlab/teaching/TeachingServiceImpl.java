package com.finlab.teaching;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.finlab.common.BusinessException;
import com.finlab.common.CurrentContext;
import com.finlab.common.DebitCredit;
import com.finlab.common.Money;
import com.finlab.grading.GradingService;
import com.finlab.grading.dto.StandardLineDto;
import com.finlab.teaching.dto.CaseView;
import com.finlab.teaching.dto.CreateCaseRequest;
import com.finlab.teaching.dto.ProgressRow;
import com.finlab.teaching.dto.TaskStatsView;
import com.finlab.teaching.dto.TaskStatsView.Bucket;
import com.finlab.teaching.infra.CaseMapper;
import com.finlab.teaching.infra.CasePO;
import com.finlab.teaching.infra.CaseStandardLineMapper;
import com.finlab.teaching.infra.CaseStandardLinePO;
import com.finlab.training.TrainingService;
import com.finlab.training.dto.PublishTaskRequest;
import com.finlab.training.dto.SubmissionView;
import com.finlab.training.dto.TrainingTaskView;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 教师端实现。只依赖 training/grading 公开接口（publishTask/listTasks/listTaskSubmissions/setStandard），
 * 不碰其内部表，守模块边界（ArchUnit）。案例库为本域自有表。
 */
@Service
public class TeachingServiceImpl implements TeachingService {

    private final CaseMapper caseMapper;
    private final CaseStandardLineMapper caseLineMapper;
    private final TrainingService trainingService;
    private final GradingService gradingService;

    public TeachingServiceImpl(CaseMapper caseMapper, CaseStandardLineMapper caseLineMapper,
                               TrainingService trainingService, GradingService gradingService) {
        this.caseMapper = caseMapper;
        this.caseLineMapper = caseLineMapper;
        this.trainingService = trainingService;
        this.gradingService = gradingService;
    }

    @Override
    public List<CaseView> listCases() {
        return caseMapper.selectList(Wrappers.<CasePO>lambdaQuery().orderByDesc(CasePO::getId)).stream()
                .map(c -> new CaseView(c.getId(), c.getTitle(), c.getIndustry(), c.getDifficulty(),
                        c.getPeriod(), c.getMode(), c.getBusinessDesc(), lines(c.getId()).size()))
                .toList();
    }

    @Override
    @Transactional
    public Long createCase(CreateCaseRequest req) {
        Long tenant = CurrentContext.tenantId();
        CasePO c = new CasePO();
        c.setTenantId(tenant);
        c.setTitle(req.title());
        c.setIndustry(req.industry());
        c.setDifficulty(req.difficulty());
        c.setPeriod(req.period());
        c.setMode(req.mode() == null ? "PRACTICE" : req.mode());
        c.setBusinessDesc(req.businessDesc());
        c.setCreatedAt(LocalDateTime.now());
        c.setVersion(0L);
        caseMapper.insert(c);
        if (req.lines() != null) {
            for (StandardLineDto l : req.lines()) {
                CaseStandardLinePO po = new CaseStandardLinePO();
                po.setTenantId(tenant);
                po.setCaseId(c.getId());
                po.setAccountCode(l.accountCode());
                po.setAccountName(l.accountName());
                po.setDirection(l.direction().name());
                po.setExpectedClosing(l.expectedClosing().value());
                po.setWeight(l.weight());
                caseLineMapper.insert(po);
            }
        }
        return c.getId();
    }

    @Override
    @Transactional
    public Long publishCase(Long caseId) {
        CasePO c = caseMapper.selectById(caseId);
        if (c == null) throw new BusinessException("CASE_NOT_FOUND", "案例不存在：" + caseId);
        // 复用 training 发布任务
        Long taskId = trainingService.publishTask(new PublishTaskRequest(
                c.getTitle(), c.getIndustry(), c.getDifficulty(), c.getPeriod(), c.getMode()));
        // 复制案例标准答案 → 该任务 grading 标准
        List<StandardLineDto> std = lines(caseId).stream()
                .map(l -> new StandardLineDto(l.getAccountCode(), l.getAccountName(),
                        DebitCredit.valueOf(l.getDirection()), new Money(l.getExpectedClosing()), l.getWeight()))
                .toList();
        gradingService.setStandard(CurrentContext.tenantId(), taskId, std);
        return taskId;
    }

    @Override
    public TaskStatsView taskStats(Long taskId) {
        String title = trainingService.listTasks().stream()
                .filter(t -> t.id().equals(taskId)).map(TrainingTaskView::title).findFirst().orElse("任务 #" + taskId);
        List<SubmissionView> subs = trainingService.listTaskSubmissions(taskId);

        int notStarted = 0, inProgress = 0, submitted = 0, graded = 0;
        int[] buckets = new int[5]; // <60, 60-69, 70-79, 80-89, 90-100
        long sum = 0; Integer max = null, min = null; int scored = 0;
        for (SubmissionView s : subs) {
            switch (s.status() == null ? "" : s.status()) {
                case "NOT_STARTED" -> notStarted++;
                case "IN_PROGRESS" -> inProgress++;
                case "SUBMITTED" -> submitted++;
                case "GRADED" -> graded++;
                default -> { }
            }
            if ("GRADED".equals(s.status()) && s.score() != null) {
                int sc = s.score();
                sum += sc; scored++;
                max = max == null ? sc : Math.max(max, sc);
                min = min == null ? sc : Math.min(min, sc);
                buckets[sc >= 90 ? 4 : sc >= 80 ? 3 : sc >= 70 ? 2 : sc >= 60 ? 1 : 0]++;
            }
        }
        Integer avg = scored == 0 ? null : (int) Math.round((double) sum / scored);
        List<Bucket> dist = List.of(
                new Bucket("<60", buckets[0]), new Bucket("60-69", buckets[1]), new Bucket("70-79", buckets[2]),
                new Bucket("80-89", buckets[3]), new Bucket("90-100", buckets[4]));
        return new TaskStatsView(taskId, title, subs.size(), notStarted, inProgress, submitted, graded,
                avg, max, min, dist);
    }

    @Override
    public List<ProgressRow> progress() {
        return trainingService.listTasks().stream().map(t -> {
            List<SubmissionView> subs = trainingService.listTaskSubmissions(t.id());
            long graded = subs.stream().filter(s -> "GRADED".equals(s.status())).count();
            int[] agg = subs.stream().filter(s -> "GRADED".equals(s.status()) && s.score() != null)
                    .mapToInt(SubmissionView::score).toArray();
            Integer avg = agg.length == 0 ? null : (int) Math.round(java.util.Arrays.stream(agg).average().orElse(0));
            return new ProgressRow(t.id(), t.title(), t.industry(), t.mode(), subs.size(), (int) graded, avg);
        }).toList();
    }

    private List<CaseStandardLinePO> lines(Long caseId) {
        return caseLineMapper.selectList(Wrappers.<CaseStandardLinePO>lambdaQuery()
                .eq(CaseStandardLinePO::getCaseId, caseId).orderByAsc(CaseStandardLinePO::getAccountCode));
    }
}
