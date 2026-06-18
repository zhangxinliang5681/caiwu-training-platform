package com.finlab.assignment;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.finlab.accounting.api.AccountSetService;
import com.finlab.accounting.api.CashierService;
import com.finlab.accounting.api.CostAccountingService;
import com.finlab.accounting.api.ReconciliationService;
import com.finlab.accounting.api.ReconciliationService.ReconStandardDto;
import com.finlab.accounting.api.ReconciliationService.StandardOutstandingDto;
import com.finlab.accounting.api.dto.BankStatementDto;
import com.finlab.accounting.api.dto.CostProductDto;
import com.finlab.accounting.api.dto.CostTaskDto;
import com.finlab.accounting.api.dto.ReceiptPaymentDto;
import com.finlab.common.BusinessException;
import com.finlab.common.CurrentContext;
import com.finlab.common.DebitCredit;
import com.finlab.common.Money;
import com.finlab.tax.TaxService;
import com.finlab.tax.dto.VatInputLineDto;
import com.finlab.tax.dto.VatSalesLineDto;
import com.finlab.tax.dto.VatTaskDto;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * S11 教学组织闭环编排器（放 bootstrap，复用 ADR-010 审计 / ADR-019 报表 / ADR-022 capstone「跨切面编排放 bootstrap」范式）。
 *
 * <p>补 S5 出纳 / S6 成本 / S7 纳税 的「教师发布→学生指派→自动判分→成绩并轨」闭环——这三域原仅学生自助跑样例、
 * 教师无法指派、得分不进成绩册。编排器<b>只调各域公开接口</b>（accounting-api 建账 + tax/cost 建题 + 各域确定性引擎判分），
 * 不碰任何域 .infra/.domain/.core；<b>不改 training 内核</b>（其 submitTask 仅会计期末余额判分，且并发期不可动）。
 * 红线:各域确定性引擎算子分、AI 不计分;得分按账套+期间<b>服务端只读读取</b>、前端不传分（防刷分,承 S8b-2 范式）。
 * S11-1 接通 TAX(增值税);COST/CASHIER 留 S11-2/3。
 */
@Service
public class AssignmentService {

    private final AssignmentMapper assignmentMapper;
    private final AssignmentSubmissionMapper submissionMapper;
    private final AccountSetService accountSetService;
    private final TaxService taxService;
    private final CostAccountingService costService;
    private final CashierService cashierService;
    private final ReconciliationService reconciliationService;
    private final ObjectMapper objectMapper;

    public AssignmentService(AssignmentMapper assignmentMapper, AssignmentSubmissionMapper submissionMapper,
                             AccountSetService accountSetService, TaxService taxService,
                             CostAccountingService costService, CashierService cashierService,
                             ReconciliationService reconciliationService, ObjectMapper objectMapper) {
        this.assignmentMapper = assignmentMapper;
        this.submissionMapper = submissionMapper;
        this.accountSetService = accountSetService;
        this.taxService = taxService;
        this.costService = costService;
        this.cashierService = cashierService;
        this.reconciliationService = reconciliationService;
        this.objectMapper = objectMapper;
    }

    // ---- 教师 ----

    /** 教师发布域作业（domain + 域案例参数 params），返回作业 id。 */
    @Transactional
    public Long publishAssignment(PublishAssignmentRequest req) {
        if (!"TAX".equals(req.domain()) && !"COST".equals(req.domain()) && !"CASHIER".equals(req.domain()))
            throw new BusinessException("ASSIGNMENT_DOMAIN_UNSUPPORTED", "暂支持 TAX/COST/CASHIER 域:" + req.domain());
        AssignmentPO a = new AssignmentPO();
        a.setTenantId(CurrentContext.tenantId());
        a.setTeacherId(CurrentContext.userId());
        a.setDomain(req.domain());
        a.setTitle(req.title());
        a.setIndustry(req.industry() == null ? "MANUFACTURING" : req.industry());
        a.setPeriod(req.period());
        a.setMode(req.mode() == null ? "PRACTICE" : req.mode());
        a.setParamsJson(req.params() == null ? null : req.params().toString());
        a.setCreatedAt(LocalDateTime.now());
        assignmentMapper.insert(a);
        return a.getId();
    }

    /** 域作业列表（本租户，排除软删）+ 已指派人数。 */
    public List<AssignmentView> listAssignments() {
        List<AssignmentView> out = new ArrayList<>();
        assignmentMapper.selectList(Wrappers.<AssignmentPO>lambdaQuery()
                        .eq(AssignmentPO::getTenantId, CurrentContext.tenantId())
                        .isNull(AssignmentPO::getDeletedAt)
                        .orderByAsc(AssignmentPO::getId))
                .forEach(a -> out.add(new AssignmentView(a.getId(), a.getDomain(), a.getTitle(), a.getIndustry(),
                        a.getPeriod(), a.getMode(), submissionCount(a.getId()))));
        return out;
    }

    /** 软删域作业（已建作答保留可追溯）。 */
    @Transactional
    public void deleteAssignment(Long assignmentId) {
        AssignmentPO a = assignmentMapper.selectById(assignmentId);
        if (a == null || a.getDeletedAt() != null) return;
        a.setDeletedAt(LocalDateTime.now());
        assignmentMapper.updateById(a);
    }

    /** 教师批改看板:某作业全班作答 + 各域引擎实时得分。 */
    public List<GradeRow> listSubmissions(Long assignmentId) {
        AssignmentPO a = requireAssignment(assignmentId);
        List<GradeRow> out = new ArrayList<>();
        submissionMapper.selectList(Wrappers.<AssignmentSubmissionPO>lambdaQuery()
                        .eq(AssignmentSubmissionPO::getAssignmentId, assignmentId)
                        .orderByAsc(AssignmentSubmissionPO::getId))
                .forEach(s -> {
                    BigDecimal score = scoreOf(a, s.getAccountSetId());
                    out.add(new GradeRow(s.getStudentId(), s.getAccountSetId(),
                            score == null ? "IN_PROGRESS" : "GRADED", score));
                });
        return out;
    }

    // ---- 学生 ----

    /** 学生指派作业列表（本人）+ 实时得分/状态。 */
    public List<StudentAssignmentView> listStudentAssignments(Long studentId) {
        List<StudentAssignmentView> out = new ArrayList<>();
        for (AssignmentPO a : assignmentMapper.selectList(Wrappers.<AssignmentPO>lambdaQuery()
                .eq(AssignmentPO::getTenantId, CurrentContext.tenantId())
                .isNull(AssignmentPO::getDeletedAt).orderByAsc(AssignmentPO::getId))) {
            AssignmentSubmissionPO sub = findSubmission(a.getId(), studentId);
            BigDecimal score = sub == null ? null : scoreOf(a, sub.getAccountSetId());
            String status = sub == null ? "NOT_STARTED" : (score == null ? "IN_PROGRESS" : "GRADED");
            out.add(new StudentAssignmentView(a.getId(), a.getDomain(), a.getTitle(), a.getPeriod(), a.getMode(),
                    status, sub == null ? null : sub.getAccountSetId(), sub == null ? null : sub.getDomainTaskId(), score));
        }
        return out;
    }

    /**
     * 学生开始/继续作答:首次建账套 + 建域任务并记录关联;幂等(已开始返回原账套/任务)。返回 {账套 id, 域任务 id}。
     * 之后学生在既有域工作区(如 TaxWorkspace)对该账套/任务作答判分,得分由编排器读各域引擎实时并轨。
     */
    @Transactional
    public StartView startAssignment(Long assignmentId, Long studentId) {
        AssignmentPO a = requireAssignment(assignmentId);
        AssignmentSubmissionPO existing = findSubmission(assignmentId, studentId);
        if (existing != null)
            return new StartView(assignmentId, existing.getAccountSetId(), existing.getDomainTaskId());

        DomainTask dt = buildDomainTask(a, studentId);
        AssignmentSubmissionPO sub = new AssignmentSubmissionPO();
        sub.setTenantId(CurrentContext.tenantId());
        sub.setAssignmentId(assignmentId);
        sub.setStudentId(studentId);
        sub.setAccountSetId(dt.accountSetId());
        sub.setDomainTaskId(dt.domainTaskId());
        sub.setStatus("IN_PROGRESS");
        sub.setCreatedAt(LocalDateTime.now());
        submissionMapper.insert(sub);
        return new StartView(assignmentId, dt.accountSetId(), dt.domainTaskId());
    }

    // ---- 域分派(只调各域公开接口) ----

    /** 按 domain 建账套 + 建域任务。S11-1 仅 TAX;COST/CASHIER 留 S11-2/3。 */
    private DomainTask buildDomainTask(AssignmentPO a, Long studentId) {
        if ("TAX".equals(a.getDomain())) {
            TaxAssignmentParams p = readParams(a, TaxAssignmentParams.class);
            Long set = accountSetService.createAccountSet(studentId, 0L, a.getIndustry(), a.getPeriod());
            Money opening = new Money(p.openingBank() == null ? new BigDecimal("1000000") : p.openingBank());
            accountSetService.setOpeningBalance(set, "1002", DebitCredit.DEBIT, opening);   // 银行存款
            accountSetService.setOpeningBalance(set, "4001", DebitCredit.CREDIT, opening);  // 实收资本(建账试算平衡)
            accountSetService.activate(set);
            List<VatSalesLineDto> sales = new ArrayList<>();
            if (p.sales() != null) for (SalesParam s : p.sales())
                sales.add(new VatSalesLineDto(s.name(), new Money(s.exclAmount()), s.rate()));
            List<VatInputLineDto> inputs = new ArrayList<>();
            if (p.inputs() != null) for (InputParam in : p.inputs())
                inputs.add(new VatInputLineDto(in.name(), new Money(in.deductibleVat())));
            Money prior = new Money(p.priorCredit() == null ? BigDecimal.ZERO : p.priorCredit());
            Long taskId = taxService.createVatTask(set, new VatTaskDto(
                    a.getPeriod(), a.getTitle(), p.taxpayerType() == null ? "GENERAL" : p.taxpayerType(),
                    a.getMode(), sales, inputs, prior));
            return new DomainTask(set, taskId);
        }
        if ("COST".equals(a.getDomain())) {
            CostAssignmentParams p = readParams(a, CostAssignmentParams.class);
            Long set = accountSetService.createAccountSet(studentId, 0L, a.getIndustry(), a.getPeriod());
            // 成本核算引擎按产品参数纯算（不依赖期初），建账后激活即可作答；为满足试算平衡录一对相等期初。
            Money opening = new Money(new BigDecimal("1000000"));
            accountSetService.setOpeningBalance(set, "1002", DebitCredit.DEBIT, opening);
            accountSetService.setOpeningBalance(set, "4001", DebitCredit.CREDIT, opening);
            accountSetService.activate(set);
            List<CostProductDto> products = new ArrayList<>();
            if (p.products() != null) for (CostProductParam cp : p.products())
                products.add(new CostProductDto(cp.name(), cp.completedQuantity(), cp.wipQuantity(),
                        cp.materialCompletionRate(), cp.processingCompletionRate(),
                        new Money(nz(cp.directMaterial())), new Money(nz(cp.directLabor())),
                        cp.laborHours(), cp.machineHours(),
                        new Money(nz(cp.fixedWipCost())), new Money(nz(cp.priorWipCost()))));
            Long taskId = costService.createTask(set, new CostTaskDto(
                    a.getPeriod(), a.getTitle(), p.method() == null ? "VARIETY" : p.method(), a.getMode(),
                    p.allocationBasis(), p.wipMethod(), new Money(nz(p.totalOverhead())), products));
            return new DomainTask(set, taskId);
        }
        if ("CASHIER".equals(a.getDomain())) {
            CashierAssignmentParams p = readParams(a, CashierAssignmentParams.class);
            Long set = accountSetService.createAccountSet(studentId, 0L, a.getIndustry(), a.getPeriod());
            Money opening = new Money(nz(p.openingBank()));
            accountSetService.setOpeningBalance(set, "1002", DebitCredit.DEBIT, opening);
            accountSetService.setOpeningBalance(set, "4001", DebitCredit.CREDIT, opening);
            accountSetService.activate(set);
            // 录企业方收付单（出纳银行日记账）
            if (p.receiptPayments() != null) for (CashierRpParam rp : p.receiptPayments())
                cashierService.recordReceiptPayment(set, a.getPeriod(), new ReceiptPaymentDto(
                        rp.kind() == null ? "BANK" : rp.kind(), rp.direction(), LocalDate.parse(rp.date()),
                        rp.summary(), new Money(nz(rp.amount())), null, null, null));
            // 录银行对账单（资料）
            if (p.bankStatement() != null) {
                List<BankStatementDto.Line> bls = new ArrayList<>();
                if (p.bankStatement().lines() != null) for (BankLineParam bl : p.bankStatement().lines())
                    bls.add(new BankStatementDto.Line(LocalDate.parse(bl.date()), bl.summary(), bl.direction(),
                            new Money(nz(bl.amount())), null));
                reconciliationService.recordBankStatement(set, new BankStatementDto(
                        a.getPeriod(), new Money(nz(p.bankStatement().endingBalance())), "MANUAL", bls));
            }
            // 设标准答案（教师给定）
            if (p.standard() != null) {
                List<StandardOutstandingDto> outs = new ArrayList<>();
                if (p.standard().outstanding() != null) for (OutstandingParam o : p.standard().outstanding())
                    outs.add(new StandardOutstandingDto(o.type(), new Money(nz(o.amount())), o.weight()));
                reconciliationService.setReconStandard(set, a.getPeriod(), new ReconStandardDto(
                        p.standard().expectBalanced(), new Money(nz(p.standard().expectedAdjusted())),
                        p.standard().balanceWeight(), outs));
            }
            return new DomainTask(set, null);   // 出纳无独立 taskId，判分按账套+期间
        }
        throw new BusinessException("ASSIGNMENT_DOMAIN_UNSUPPORTED", "暂不支持 domain:" + a.getDomain());
    }

    private static BigDecimal nz(BigDecimal v) { return v == null ? BigDecimal.ZERO : v; }

    /** 按账套+期间读各域确定性引擎最新得分(只读不重算);未做返回 null。 */
    private BigDecimal scoreOf(AssignmentPO a, Long accountSetId) {
        if (accountSetId == null) return null;
        if ("TAX".equals(a.getDomain())) return taxService.latestVatScore(accountSetId, a.getPeriod());
        if ("COST".equals(a.getDomain())) return costService.latestCostScore(accountSetId, a.getPeriod());
        if ("CASHIER".equals(a.getDomain())) return reconciliationService.latestReconScore(accountSetId, a.getPeriod());
        return null;
    }

    // ---- 内部 ----

    private int submissionCount(Long assignmentId) {
        return Math.toIntExact(submissionMapper.selectCount(Wrappers.<AssignmentSubmissionPO>lambdaQuery()
                .eq(AssignmentSubmissionPO::getAssignmentId, assignmentId)));
    }

    private AssignmentSubmissionPO findSubmission(Long assignmentId, Long studentId) {
        return submissionMapper.selectOne(Wrappers.<AssignmentSubmissionPO>lambdaQuery()
                .eq(AssignmentSubmissionPO::getAssignmentId, assignmentId)
                .eq(AssignmentSubmissionPO::getStudentId, studentId).last("limit 1"));
    }

    private AssignmentPO requireAssignment(Long assignmentId) {
        AssignmentPO a = assignmentMapper.selectById(assignmentId);
        if (a == null || a.getDeletedAt() != null)
            throw new BusinessException("ASSIGNMENT_NOT_FOUND", "域作业不存在:" + assignmentId);
        return a;
    }

    private <T> T readParams(AssignmentPO a, Class<T> type) {
        try {
            if (a.getParamsJson() == null) throw new BusinessException("ASSIGNMENT_PARAMS_MISSING", "作业参数缺失:" + a.getId());
            return objectMapper.readValue(a.getParamsJson(), type);
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException("ASSIGNMENT_PARAMS_INVALID", "作业参数解析失败:" + e.getMessage());
        }
    }

    private record DomainTask(Long accountSetId, Long domainTaskId) {}

    // ---- 入参 / 视图 ----

    /** 发布域作业入参。params=域案例参数(JSON,按 domain 解释:TAX→TaxAssignmentParams)。 */
    public record PublishAssignmentRequest(String domain, String title, String industry, String period, String mode,
                                           JsonNode params) {}

    /** TAX 域案例参数:纳税人类型 + 期初银行存款 + 销项/进项明细 + 上期留抵。 */
    public record TaxAssignmentParams(String taxpayerType, BigDecimal openingBank,
                                      List<SalesParam> sales, List<InputParam> inputs, BigDecimal priorCredit) {}
    public record SalesParam(String name, BigDecimal exclAmount, BigDecimal rate) {}
    public record InputParam(String name, BigDecimal deductibleVat) {}

    /** COST 域案例参数（成本核算题：方法/分配标准/在产品法/待分配制造费用 + 产品集）。金额用 BigDecimal，编排器映射为 Money。 */
    public record CostAssignmentParams(String method, String allocationBasis, String wipMethod,
                                       BigDecimal totalOverhead, List<CostProductParam> products) {}
    public record CostProductParam(String name, BigDecimal completedQuantity, BigDecimal wipQuantity,
                                   BigDecimal materialCompletionRate, BigDecimal processingCompletionRate,
                                   BigDecimal directMaterial, BigDecimal directLabor,
                                   BigDecimal laborHours, BigDecimal machineHours,
                                   BigDecimal fixedWipCost, BigDecimal priorWipCost) {}

    /** CASHIER 域案例参数：期初银行 + 企业方收付单 + 银行对账单(资料) + 标准答案(教师给定)。 */
    public record CashierAssignmentParams(BigDecimal openingBank, List<CashierRpParam> receiptPayments,
                                          BankStatementParam bankStatement, ReconStandardParam standard) {}
    public record CashierRpParam(String kind, String direction, String date, String summary, BigDecimal amount) {}
    public record BankStatementParam(BigDecimal endingBalance, List<BankLineParam> lines) {}
    public record BankLineParam(String date, String summary, String direction, BigDecimal amount) {}
    public record ReconStandardParam(boolean expectBalanced, BigDecimal expectedAdjusted, int balanceWeight,
                                     List<OutstandingParam> outstanding) {}
    public record OutstandingParam(String type, BigDecimal amount, int weight) {}

    public record AssignmentView(Long id, String domain, String title, String industry, String period, String mode,
                                 int submissionCount) {}
    public record StudentAssignmentView(Long assignmentId, String domain, String title, String period, String mode,
                                        String status, Long accountSetId, Long domainTaskId, BigDecimal score) {}
    public record StartView(Long assignmentId, Long accountSetId, Long domainTaskId) {}
    public record GradeRow(Long studentId, Long accountSetId, String status, BigDecimal score) {}
}
