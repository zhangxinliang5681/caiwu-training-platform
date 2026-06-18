package com.finlab.capstone;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.finlab.analysis.FinancialAnalysisService;
import com.finlab.common.BusinessException;
import com.finlab.common.CurrentContext;
import com.finlab.common.DebitCredit;
import com.finlab.grading.GradingService;
import com.finlab.grading.dto.GradingResultView;
import com.finlab.grading.dto.StandardLineDto;
import com.finlab.tax.TaxService;
import com.finlab.teaching.TeachingService;
import com.finlab.teaching.dto.CreateCaseRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * S8b 分行业综合案例编排器（放 bootstrap，复用 ADR-010 审计 / ADR-019 报表导出"跨切面编排放 bootstrap"范式）。
 *
 * <p>只调各域<b>公开接口</b>编排，不碰任何域 .infra/.domain/.core（ArchUnit 守）：
 * 会计环节复用 {@link TeachingService#publishCase}（→ training_task + grading 标准答案）+ {@link GradingService} 判分。
 * S8b-1 综合成绩=会计分；纳税(S7)/财务分析(S8a)环节联动判分留 S8b-2（届时放宽 tax/analysis outermost）。
 * 红线：各域确定性引擎算子分、AI 不计分；行业无关（industry 为字段）。
 */
@Service
public class CapstoneService {

    private final CapstoneCaseMapper caseMapper;
    private final CapstoneBusinessEventMapper eventMapper;
    private final TeachingService teachingService;
    private final GradingService gradingService;
    private final TaxService taxService;
    private final FinancialAnalysisService analysisService;

    public CapstoneService(CapstoneCaseMapper caseMapper, CapstoneBusinessEventMapper eventMapper,
                           TeachingService teachingService, GradingService gradingService,
                           TaxService taxService, FinancialAnalysisService analysisService) {
        this.caseMapper = caseMapper;
        this.eventMapper = eventMapper;
        this.teachingService = teachingService;
        this.gradingService = gradingService;
        this.taxService = taxService;
        this.analysisService = analysisService;
    }

    /**
     * 新建综合案例（教师出题 / 种子预置共用）：底层会计案例走 {@link TeachingService#createCase}（标准答案即会计判分基准），
     * 再落 capstone_case + 业务事件。返回综合案例 id。
     */
    @Transactional
    public Long createComprehensiveCase(CreateComprehensiveCaseRequest req) {
        validateStandardBalanced(req.accountingStandard());
        Long teachingCaseId = teachingService.createCase(new CreateCaseRequest(
                req.title(), req.industry(), req.difficulty(), req.period(), req.mode(),
                req.businessDesc(), req.accountingStandard()));
        CapstoneCasePO c = new CapstoneCasePO();
        c.setTenantId(CurrentContext.tenantId());
        c.setTeachingCaseId(teachingCaseId);
        c.setSeedKey(req.seedKey());
        c.setTitle(req.title());
        c.setIndustry(req.industry());
        c.setPeriod(req.period());
        c.setMode(req.mode() == null ? "PRACTICE" : req.mode());
        c.setBusinessDesc(req.businessDesc());
        c.setAccountingWeight(req.accountingWeight());
        c.setTaxWeight(req.taxWeight());
        c.setAnalysisWeight(req.analysisWeight());
        c.setCreatedAt(LocalDateTime.now());
        caseMapper.insert(c);
        int auto = 1;
        if (req.events() != null) for (BusinessEventDto e : req.events()) {
            CapstoneBusinessEventPO po = new CapstoneBusinessEventPO();
            po.setCaseId(c.getId());
            po.setSeq(e.seq() == 0 ? auto : e.seq());
            po.setEventDate(e.eventDate());
            po.setDocType(e.docType());
            po.setSummary(e.summary());
            po.setAmount(e.amount());
            po.setNote(e.note());
            eventMapper.insert(po);
            auto++;
        }
        return c.getId();
    }

    /** 按种子键查综合案例 id（种子幂等用）；无则 null。 */
    public Long findBySeedKey(String seedKey) {
        CapstoneCasePO c = caseMapper.selectOne(Wrappers.<CapstoneCasePO>lambdaQuery()
                .eq(CapstoneCasePO::getTenantId, CurrentContext.tenantId())
                .eq(CapstoneCasePO::getSeedKey, seedKey)
                .isNull(CapstoneCasePO::getDeletedAt).last("limit 1"));
        return c == null ? null : c.getId();
    }

    /** 综合案例列表（本租户，排除已软删）。 */
    public List<CapstoneCaseView> listCases() {
        List<CapstoneCaseView> out = new ArrayList<>();
        caseMapper.selectList(Wrappers.<CapstoneCasePO>lambdaQuery()
                        .eq(CapstoneCasePO::getTenantId, CurrentContext.tenantId())
                        .isNull(CapstoneCasePO::getDeletedAt)
                        .orderByAsc(CapstoneCasePO::getId))
                .forEach(c -> out.add(toView(c, eventCount(c.getId()))));
        return out;
    }

    /** 软删综合案例（教师出题维护；底层 teaching 案例与业务事件保留可追溯，仅综合案例置 deletedAt）。幂等：已删再删无副作用。 */
    @Transactional
    public void deleteCase(Long caseId) {
        CapstoneCasePO c = caseMapper.selectById(caseId);
        if (c == null || c.getDeletedAt() != null) return;
        c.setDeletedAt(LocalDateTime.now());
        caseMapper.updateById(c);
    }

    /** 综合案例详情 + 业务事件清单（原始单据）。 */
    public CapstoneCaseDetailView caseDetail(Long caseId) {
        CapstoneCasePO c = requireCase(caseId);
        List<BusinessEventView> events = new ArrayList<>();
        eventMapper.selectList(Wrappers.<CapstoneBusinessEventPO>lambdaQuery()
                        .eq(CapstoneBusinessEventPO::getCaseId, caseId)
                        .orderByAsc(CapstoneBusinessEventPO::getSeq))
                .forEach(e -> events.add(new BusinessEventView(e.getSeq(), e.getEventDate(), e.getDocType(),
                        e.getSummary(), e.getAmount(), e.getNote())));
        return new CapstoneCaseDetailView(toView(c, events.size()), events);
    }

    /**
     * 发布综合案例的会计环节为实训任务：复用 {@link TeachingService#publishCase}（底层会计案例→training_task+标准答案），
     * 返回会计任务 id。学生在该任务下建账做账、提交即 S2 期末余额判分。
     */
    public PublishView publish(Long caseId) {
        CapstoneCasePO c = requireCase(caseId);
        Long accountingTaskId = teachingService.publishCase(c.getTeachingCaseId());
        return new PublishView(caseId, accountingTaskId);
    }

    /**
     * 综合成绩（S8b-2 三域联动）：会计（grading 判分结果）+ 纳税（本账套+期间最新增值税申报分）+ 财务分析（最新分析分）按权重合成。
     *
     * <p>各子分由各域<b>既有确定性引擎</b>算（会计=期末余额比对、税=VatFilingGrading、分析=FinancialAnalysisGrading），
     * 编排器只读取、不重算，<b>AI 不计分</b>（承红线）。税/分析按 {@code accountSetId}+案例期间服务端权威读取（学生在各自工作区对同一账套做完即可），
     * <b>无需前端传分</b>。综合分 = Σ(子分×环节权重) ÷ Σ已完成环节权重（<b>按已完成环节权重归一</b>，未做环节不计入分母、不拉低分数）。
     */
    public CompositeScoreView compositeScore(Long caseId, Long accountingStudentTaskId, Long accountSetId) {
        CapstoneCasePO c = requireCase(caseId);
        GradingResultView r = gradingService.getResult(accountingStudentTaskId);
        Integer accountingScore = r == null ? null : r.score();
        BigDecimal taxScore = accountSetId == null ? null : taxService.latestVatScore(accountSetId, c.getPeriod());
        BigDecimal analysisScore = accountSetId == null ? null : analysisService.latestAnalysisScore(accountSetId, c.getPeriod());

        BigDecimal weightedSum = BigDecimal.ZERO;
        int presentWeight = 0;
        if (accountingScore != null) {
            weightedSum = weightedSum.add(BigDecimal.valueOf(accountingScore).multiply(BigDecimal.valueOf(c.getAccountingWeight())));
            presentWeight += c.getAccountingWeight();
        }
        if (taxScore != null) {
            weightedSum = weightedSum.add(taxScore.multiply(BigDecimal.valueOf(c.getTaxWeight())));
            presentWeight += c.getTaxWeight();
        }
        if (analysisScore != null) {
            weightedSum = weightedSum.add(analysisScore.multiply(BigDecimal.valueOf(c.getAnalysisWeight())));
            presentWeight += c.getAnalysisWeight();
        }
        BigDecimal composite = presentWeight == 0 ? null
                : weightedSum.divide(BigDecimal.valueOf(presentWeight), 2, RoundingMode.HALF_UP);

        return new CompositeScoreView(accountingScore, taxScore, analysisScore, composite,
                c.getAccountingWeight(), c.getTaxWeight(), c.getAnalysisWeight());
    }

    // ---- 内部 ----

    private int eventCount(Long caseId) {
        return Math.toIntExact(eventMapper.selectCount(Wrappers.<CapstoneBusinessEventPO>lambdaQuery()
                .eq(CapstoneBusinessEventPO::getCaseId, caseId)));
    }

    private CapstoneCasePO requireCase(Long caseId) {
        CapstoneCasePO c = caseMapper.selectById(caseId);
        if (c == null || c.getDeletedAt() != null) throw new BusinessException("CAPSTONE_CASE_NOT_FOUND", "综合案例不存在：" + caseId);
        return c;
    }

    /** 校验会计标准答案试算平衡（借方期末余额合计＝贷方合计），不平衡拒绝建题（教师出题白盒安全，承借贷平衡红线）。 */
    private void validateStandardBalanced(List<StandardLineDto> std) {
        if (std == null || std.isEmpty()) return;
        BigDecimal debit = BigDecimal.ZERO, credit = BigDecimal.ZERO;
        for (StandardLineDto l : std) {
            BigDecimal amt = l.expectedClosing() == null ? BigDecimal.ZERO : l.expectedClosing().value();
            if (l.direction() == DebitCredit.DEBIT) debit = debit.add(amt);
            else credit = credit.add(amt);
        }
        if (debit.compareTo(credit) != 0)
            throw new BusinessException("CAPSTONE_STANDARD_UNBALANCED",
                    "综合案例会计标准答案试算不平衡：借方合计 " + debit + " ≠ 贷方合计 " + credit);
    }

    private CapstoneCaseView toView(CapstoneCasePO c, int eventCount) {
        return new CapstoneCaseView(c.getId(), c.getTeachingCaseId(), c.getTitle(), c.getIndustry(),
                c.getPeriod(), c.getMode(), c.getBusinessDesc(),
                c.getAccountingWeight(), c.getTaxWeight(), c.getAnalysisWeight(), eventCount);
    }

    // ---- 入参 / 视图 ----

    /** 新建综合案例入参（教师出题/种子）：会计标准答案复用 grading StandardLineDto；events=业务事件清单。 */
    public record CreateComprehensiveCaseRequest(String title, String industry, String difficulty, String period,
                                                 String mode, String businessDesc,
                                                 int accountingWeight, int taxWeight, int analysisWeight,
                                                 List<StandardLineDto> accountingStandard,
                                                 List<BusinessEventDto> events, String seedKey) {}

    /** 业务事件入参（seq=0 则按顺序自动编号）。 */
    public record BusinessEventDto(int seq, String eventDate, String docType, String summary,
                                   BigDecimal amount, String note) {}

    public record CapstoneCaseView(Long id, Long teachingCaseId, String title, String industry,
                                   String period, String mode, String businessDesc,
                                   int accountingWeight, int taxWeight, int analysisWeight, int eventCount) {}

    public record BusinessEventView(int seq, String eventDate, String docType, String summary,
                                    BigDecimal amount, String note) {}

    public record CapstoneCaseDetailView(CapstoneCaseView caseInfo, List<BusinessEventView> events) {}

    public record PublishView(Long caseId, Long accountingTaskId) {}

    /** 综合成绩。accountingScore=会计分（int），taxScore/analysisScore=各环节最新分（BigDecimal，未做为 null）；compositeScore=按已完成环节权重归一。 */
    public record CompositeScoreView(Integer accountingScore, BigDecimal taxScore, BigDecimal analysisScore,
                                     BigDecimal compositeScore,
                                     int accountingWeight, int taxWeight, int analysisWeight) {}
}
