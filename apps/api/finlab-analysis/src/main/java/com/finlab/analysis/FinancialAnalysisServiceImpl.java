package com.finlab.analysis;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.finlab.accounting.api.ReportingService;
import com.finlab.analysis.domain.FinancialDataFromBooks;
import com.finlab.analysis.domain.FinancialDataFromBooks.BookFigures;
import com.finlab.analysis.domain.FinancialAnalysisGrading;
import com.finlab.analysis.domain.FinancialAnalysisGrading.GradeResult;
import com.finlab.analysis.domain.FinancialAnalysisGrading.StandardLine;
import com.finlab.analysis.domain.FinancialRatio;
import com.finlab.analysis.domain.FinancialRatio.AnalysisResult;
import com.finlab.analysis.domain.FinancialRatio.FinancialData;
import com.finlab.analysis.dto.FinancialAnalysisTaskDto;
import com.finlab.analysis.infra.*;
import com.finlab.common.BusinessException;
import com.finlab.common.CurrentContext;
import com.finlab.common.Money;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 财务分析实训（S8a）实现。
 *
 * <p>白盒算比率/判分委托纯 Java {@link FinancialRatio}/{@link FinancialAnalysisGrading}（同引擎双用，零口径漂移）。
 * 红线：账套隔离、判分确定性、提交幂等、Money/BigDecimal、AI 不计分。无过账/缴款步骤。
 */
@Service
public class FinancialAnalysisServiceImpl implements FinancialAnalysisService {

    private final AnalysisTaskMapper taskMapper;
    private final AnalysisSubmissionMapper submissionMapper;
    private final AnalysisSubmissionAnswerMapper answerMapper;
    private final ReportingService reportingService;

    public FinancialAnalysisServiceImpl(AnalysisTaskMapper taskMapper,
                                        AnalysisSubmissionMapper submissionMapper,
                                        AnalysisSubmissionAnswerMapper answerMapper,
                                        ReportingService reportingService) {
        this.taskMapper = taskMapper;
        this.submissionMapper = submissionMapper;
        this.answerMapper = answerMapper;
        this.reportingService = reportingService;
    }

    @Override
    @Transactional
    public Long createAnalysisTask(Long accountSetId, FinancialAnalysisTaskDto dto) {
        try {
            FinancialRatio.compute(buildData(dto));
        } catch (IllegalArgumentException ex) {
            throw new BusinessException("ANALYSIS_CASE_INVALID", ex.getMessage());
        }
        AnalysisTaskPO task = new AnalysisTaskPO();
        task.setTenantId(CurrentContext.tenantId());
        task.setAccountSetId(accountSetId);
        task.setPeriod(dto.period());
        task.setTitle(dto.title());
        task.setMode(dto.mode() == null ? "PRACTICE" : dto.mode());
        task.setCurrentAssets(amt(dto.currentAssets()));
        task.setInventory(amt(dto.inventory()));
        task.setAccountsReceivable(amt(dto.accountsReceivable()));
        task.setTotalAssets(amt(dto.totalAssets()));
        task.setCurrentLiabilities(amt(dto.currentLiabilities()));
        task.setTotalLiabilities(amt(dto.totalLiabilities()));
        task.setOwnerEquity(amt(dto.ownerEquity()));
        task.setRevenue(amt(dto.revenue()));
        task.setOperatingCost(amt(dto.operatingCost()));
        task.setNetProfit(amt(dto.netProfit()));
        task.setPriorRevenue(amt(dto.priorRevenue()));
        task.setPriorNetProfit(amt(dto.priorNetProfit()));
        task.setPriorTotalAssets(amt(dto.priorTotalAssets()));
        task.setPriorOwnerEquity(amt(dto.priorOwnerEquity()));
        task.setCreatedAt(LocalDateTime.now());
        taskMapper.insert(task);
        return task.getId();
    }

    @Override
    public AnalysisResultView standardAnswer(Long taskId) {
        AnalysisResult r = FinancialRatio.compute(buildData(requireTask(taskId)));
        List<RatioView> ratios = new ArrayList<>();
        r.ratios().forEach(x -> ratios.add(new RatioView(x.key(), x.value(), x.unit().name())));
        return new AnalysisResultView(ratios, r.expectedAnswers());
    }

    @Override
    @Transactional
    public AnalysisSubmitView submit(Long taskId, Map<String, BigDecimal> answer, String idempotencyKey) {
        AnalysisTaskPO task = requireTask(taskId);

        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            AnalysisSubmissionPO existing = submissionMapper.selectOne(Wrappers.<AnalysisSubmissionPO>lambdaQuery()
                    .eq(AnalysisSubmissionPO::getAccountSetId, task.getAccountSetId())
                    .eq(AnalysisSubmissionPO::getIdempotencyKey, idempotencyKey));
            if (existing != null) return buildSubmitView(stdOf(task), loadAnswers(existing.getId()));
        }

        var std = stdOf(task);
        var grade = FinancialAnalysisGrading.grade(std, answer);

        AnalysisSubmissionPO sub = new AnalysisSubmissionPO();
        sub.setTenantId(CurrentContext.tenantId());
        sub.setAccountSetId(task.getAccountSetId());
        sub.setTaskId(taskId);
        sub.setStudentId(CurrentContext.userId());
        sub.setScore(grade.score());
        sub.setEarnedWeight(grade.earnedWeight());
        sub.setTotalWeight(grade.totalWeight());
        sub.setStatus("GRADED");
        sub.setIdempotencyKey(idempotencyKey);
        sub.setCreatedAt(LocalDateTime.now());
        submissionMapper.insert(sub);

        if (answer != null) answer.forEach((k, v) -> {
            AnalysisSubmissionAnswerPO a = new AnalysisSubmissionAnswerPO();
            a.setSubmissionId(sub.getId());
            a.setLineKey(k);
            a.setLineValue(v);
            answerMapper.insert(a);
        });

        return buildSubmitView(std, answer);
    }

    @Override
    public PrefillView prefillFromBooks(Long accountSetId, String period) {
        BookFigures f = FinancialDataFromBooks.map(
                reportingService.trialBalance(accountSetId, period),
                reportingService.balanceSheet(accountSetId, period),
                reportingService.incomeStatement(accountSetId, period));
        return new PrefillView(f.currentAssets(), f.inventory(), f.accountsReceivable(), f.totalAssets(),
                f.currentLiabilities(), f.totalLiabilities(), f.ownerEquity(), f.revenue(), f.operatingCost(),
                f.netProfit());
    }

    @Override
    public BigDecimal latestAnalysisScore(Long accountSetId, String period) {
        List<Long> taskIds = taskMapper.selectList(Wrappers.<AnalysisTaskPO>lambdaQuery()
                        .eq(AnalysisTaskPO::getAccountSetId, accountSetId).eq(AnalysisTaskPO::getPeriod, period))
                .stream().map(AnalysisTaskPO::getId).toList();
        if (taskIds.isEmpty()) return null;
        AnalysisSubmissionPO sub = submissionMapper.selectOne(Wrappers.<AnalysisSubmissionPO>lambdaQuery()
                .in(AnalysisSubmissionPO::getTaskId, taskIds)
                .orderByDesc(AnalysisSubmissionPO::getId).last("limit 1"));
        return sub == null ? null : sub.getScore();
    }

    // ---- 内部 ----

    private List<StandardLine> stdOf(AnalysisTaskPO task) {
        return FinancialAnalysisGrading.defaultStandard(FinancialRatio.compute(buildData(task)));
    }

    private AnalysisSubmitView buildSubmitView(List<StandardLine> std, Map<String, BigDecimal> answer) {
        GradeResult grade = FinancialAnalysisGrading.grade(std, answer);
        Map<String, FinancialAnalysisGrading.LineResult> byKey = new LinkedHashMap<>();
        grade.lines().forEach(l -> byKey.put(l.key(), l));
        List<LineView> lines = new ArrayList<>();
        for (StandardLine sl : std) {
            var lr = byKey.get(sl.key());
            BigDecimal ans = answer == null ? null : answer.get(sl.key());
            lines.add(new LineView(sl.key(), sl.expected(), ans, sl.weight(), lr.earned(), lr.status()));
        }
        return new AnalysisSubmitView(grade.score(), grade.earnedWeight(), grade.totalWeight(), lines);
    }

    private Map<String, BigDecimal> loadAnswers(Long submissionId) {
        Map<String, BigDecimal> m = new LinkedHashMap<>();
        answerMapper.selectList(Wrappers.<AnalysisSubmissionAnswerPO>lambdaQuery()
                        .eq(AnalysisSubmissionAnswerPO::getSubmissionId, submissionId))
                .forEach(a -> m.put(a.getLineKey(), a.getLineValue()));
        return m;
    }

    private AnalysisTaskPO requireTask(Long taskId) {
        AnalysisTaskPO task = taskMapper.selectById(taskId);
        if (task == null) throw new BusinessException("ANALYSIS_TASK_NOT_FOUND", "财务分析题不存在：" + taskId);
        return task;
    }

    private FinancialData buildData(AnalysisTaskPO t) {
        return new FinancialData(
                new Money(t.getCurrentAssets()), new Money(t.getInventory()), new Money(t.getAccountsReceivable()),
                new Money(t.getTotalAssets()), new Money(t.getCurrentLiabilities()), new Money(t.getTotalLiabilities()),
                new Money(t.getOwnerEquity()), new Money(t.getRevenue()), new Money(t.getOperatingCost()),
                new Money(t.getNetProfit()),
                moneyOf(t.getPriorRevenue()), moneyOf(t.getPriorNetProfit()),
                moneyOf(t.getPriorTotalAssets()), moneyOf(t.getPriorOwnerEquity()));
    }

    private FinancialData buildData(FinancialAnalysisTaskDto d) {
        return new FinancialData(
                nz(d.currentAssets()), nz(d.inventory()), nz(d.accountsReceivable()), nz(d.totalAssets()),
                nz(d.currentLiabilities()), nz(d.totalLiabilities()), nz(d.ownerEquity()),
                nz(d.revenue()), nz(d.operatingCost()), nz(d.netProfit()),
                nz(d.priorRevenue()), nz(d.priorNetProfit()), nz(d.priorTotalAssets()), nz(d.priorOwnerEquity()));
    }

    /** PO 列可能为 NULL（旧 S8a 题无发展能力项）→ 还原为 null（引擎按 0 跳过增长率）。 */
    private static Money moneyOf(BigDecimal v) { return v == null ? null : new Money(v); }

    private static Money nz(Money m) { return m == null ? Money.ZERO : m; }

    private static BigDecimal amt(Money m) { return m == null ? BigDecimal.ZERO : m.value(); }
}
