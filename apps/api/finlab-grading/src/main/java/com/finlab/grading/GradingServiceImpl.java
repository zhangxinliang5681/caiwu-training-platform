package com.finlab.grading;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.finlab.accounting.api.ReportingService;
import com.finlab.accounting.api.ReportingService.TrialBalanceRow;
import com.finlab.common.BusinessException;
import com.finlab.common.DebitCredit;
import com.finlab.common.Money;
import com.finlab.grading.domain.ActualBalance;
import com.finlab.grading.domain.GradingEngine;
import com.finlab.grading.domain.GradingResult;
import com.finlab.grading.domain.LineOutcome;
import com.finlab.grading.domain.StandardLine;
import com.finlab.grading.dto.GradeRequest;
import com.finlab.grading.dto.GradingResultView;
import com.finlab.grading.dto.LineResultView;
import com.finlab.grading.dto.StandardLineDto;
import com.finlab.grading.infra.GradingResultLineMapper;
import com.finlab.grading.infra.GradingResultLinePO;
import com.finlab.grading.infra.GradingResultMapper;
import com.finlab.grading.infra.GradingResultPO;
import com.finlab.grading.infra.GradingStandardLineMapper;
import com.finlab.grading.infra.GradingStandardLinePO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 判分实现：标准答案维护 + 拉取学生账套期末余额 → 纯领域引擎比对 → 落库（幂等覆盖）。
 * 只通过 {@link ReportingService}（accounting-api）读账，绝不改账。
 */
@Service
public class GradingServiceImpl implements GradingService {

    private final GradingStandardLineMapper standardMapper;
    private final GradingResultMapper resultMapper;
    private final GradingResultLineMapper resultLineMapper;
    private final ReportingService reportingService;
    private final GradingEngine engine = new GradingEngine();

    public GradingServiceImpl(GradingStandardLineMapper standardMapper, GradingResultMapper resultMapper,
                              GradingResultLineMapper resultLineMapper, ReportingService reportingService) {
        this.standardMapper = standardMapper;
        this.resultMapper = resultMapper;
        this.resultLineMapper = resultLineMapper;
        this.reportingService = reportingService;
    }

    @Override
    @Transactional
    public void setStandard(Long tenantId, Long taskId, List<StandardLineDto> lines) {
        // 覆盖式：清空旧答案再写入
        standardMapper.delete(Wrappers.<GradingStandardLinePO>lambdaQuery()
                .eq(GradingStandardLinePO::getTaskId, taskId));
        LocalDateTime now = LocalDateTime.now();
        for (StandardLineDto l : lines) {
            GradingStandardLinePO po = new GradingStandardLinePO();
            po.setTenantId(tenantId);
            po.setTaskId(taskId);
            po.setAccountCode(l.accountCode());
            po.setAccountName(l.accountName());
            po.setDirection(l.direction().name());
            po.setExpectedClosing(l.expectedClosing().value());
            po.setWeight(l.weight());
            po.setCreatedAt(now);
            po.setVersion(0L);
            standardMapper.insert(po);
        }
    }

    @Override
    public List<StandardLineDto> getStandard(Long tenantId, Long taskId) {
        return standardMapper.selectList(Wrappers.<GradingStandardLinePO>lambdaQuery()
                        .eq(GradingStandardLinePO::getTaskId, taskId)
                        .orderByAsc(GradingStandardLinePO::getAccountCode)).stream()
                .map(p -> new StandardLineDto(p.getAccountCode(), p.getAccountName(),
                        DebitCredit.valueOf(p.getDirection()), new Money(p.getExpectedClosing()), p.getWeight()))
                .toList();
    }

    @Override
    @Transactional
    public GradingResultView grade(GradeRequest req) {
        // 1. 标准答案
        List<StandardLine> standard = standardMapper.selectList(Wrappers.<GradingStandardLinePO>lambdaQuery()
                        .eq(GradingStandardLinePO::getTaskId, req.taskId())
                        .orderByAsc(GradingStandardLinePO::getAccountCode)).stream()
                .map(p -> new StandardLine(p.getAccountCode(), p.getAccountName(),
                        DebitCredit.valueOf(p.getDirection()), new Money(p.getExpectedClosing()), p.getWeight()))
                .toList();

        // 2. 学生账套期末余额（科目余额表，读侧）
        Map<String, ActualBalance> actuals = new LinkedHashMap<>();
        for (TrialBalanceRow row : reportingService.trialBalance(req.accountSetId(), req.period()).rows()) {
            actuals.put(row.accountCode(), new ActualBalance(row.accountCode(), row.closing()));
        }

        // 3. 纯领域比对（缺标准答案时引擎抛 STANDARD_NOT_SET）
        GradingResult result = engine.grade(standard, actuals);

        // 4. 幂等落库：清旧结果（表头+明细）再写入
        GradingResultPO old = resultMapper.selectOne(Wrappers.<GradingResultPO>lambdaQuery()
                .eq(GradingResultPO::getStudentTaskId, req.studentTaskId()));
        if (old != null) {
            resultLineMapper.delete(Wrappers.<GradingResultLinePO>lambdaQuery()
                    .eq(GradingResultLinePO::getGradingResultId, old.getId()));
            resultMapper.deleteById(old.getId());
        }
        GradingResultPO header = new GradingResultPO();
        header.setTenantId(req.tenantId());
        header.setStudentTaskId(req.studentTaskId());
        header.setTaskId(req.taskId());
        header.setStudentId(req.studentId());
        header.setAccountSetId(req.accountSetId());
        header.setScore(result.score());
        header.setTotalWeight(result.totalWeight());
        header.setEarnedWeight(result.earnedWeight());
        header.setGradedAt(LocalDateTime.now());
        header.setVersion(0L);
        resultMapper.insert(header);

        for (LineOutcome o : result.lines()) {
            GradingResultLinePO po = new GradingResultLinePO();
            po.setTenantId(req.tenantId());
            po.setGradingResultId(header.getId());
            po.setAccountCode(o.accountCode());
            po.setAccountName(o.accountName());
            po.setExpectedDirection(o.expectedDirection().name());
            po.setExpectedClosing(o.expectedClosing().value());
            po.setActualClosing(o.actualClosing() == null ? null : o.actualClosing().value());
            po.setStatus(o.status().name());
            po.setEarnedPoints(o.earnedPoints());
            po.setWeight(o.weight());
            po.setMessage(o.message());
            resultLineMapper.insert(po);
        }

        return toView(result);
    }

    @Override
    @Transactional
    public GradingResultView review(Long studentTaskId, int reviewedScore, Long reviewerId, String comment) {
        GradingResultPO header = resultMapper.selectOne(Wrappers.<GradingResultPO>lambdaQuery()
                .eq(GradingResultPO::getStudentTaskId, studentTaskId));
        if (header == null) {
            throw new BusinessException("RESULT_NOT_FOUND", "尚未判分，无法复核：" + studentTaskId);
        }
        header.setReviewedScore(reviewedScore);
        header.setReviewerId(reviewerId);
        header.setReviewComment(comment);
        header.setReviewedAt(LocalDateTime.now());
        resultMapper.updateById(header);
        return getResult(studentTaskId);
    }

    @Override
    public GradingResultView getResult(Long studentTaskId) {
        GradingResultPO header = resultMapper.selectOne(Wrappers.<GradingResultPO>lambdaQuery()
                .eq(GradingResultPO::getStudentTaskId, studentTaskId));
        if (header == null) return null;
        List<LineResultView> lines = resultLineMapper.selectList(Wrappers.<GradingResultLinePO>lambdaQuery()
                        .eq(GradingResultLinePO::getGradingResultId, header.getId())
                        .orderByAsc(GradingResultLinePO::getAccountCode)).stream()
                .map(p -> new LineResultView(p.getAccountCode(), p.getAccountName(), p.getExpectedDirection(),
                        new Money(p.getExpectedClosing()),
                        p.getActualClosing() == null ? null : new Money(p.getActualClosing()),
                        p.getStatus(), p.getEarnedPoints(), p.getWeight(), p.getMessage()))
                .toList();
        int auto = header.getScore();
        Integer reviewed = header.getReviewedScore();
        int effective = reviewed != null ? reviewed : auto;
        return new GradingResultView(effective, auto, reviewed, header.getReviewComment(),
                header.getTotalWeight(), header.getEarnedWeight(), lines);
    }

    /** 自动判分新鲜结果视图：生效分=自动分，尚无人工复核。 */
    private static GradingResultView toView(GradingResult r) {
        List<LineResultView> lines = r.lines().stream()
                .map(o -> new LineResultView(o.accountCode(), o.accountName(), o.expectedDirection().name(),
                        o.expectedClosing(), o.actualClosing(), o.status().name(),
                        o.earnedPoints(), o.weight(), o.message()))
                .toList();
        return new GradingResultView(r.score(), r.score(), null, null, r.totalWeight(), r.earnedWeight(), lines);
    }
}
