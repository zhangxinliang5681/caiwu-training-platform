package com.finlab.tax;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.finlab.accounting.api.AccountingService;
import com.finlab.accounting.api.CatalogService;
import com.finlab.accounting.api.dto.CashFlowItemView;
import com.finlab.accounting.api.dto.VoucherDto;
import com.finlab.accounting.api.dto.VoucherEntryDto;
import com.finlab.common.BusinessException;
import com.finlab.common.CurrentContext;
import com.finlab.common.Money;
import com.finlab.tax.domain.SurtaxCalculation;
import com.finlab.tax.domain.SurtaxCalculation.SurtaxCase;
import com.finlab.tax.domain.SurtaxCalculation.SurtaxResult;
import com.finlab.tax.domain.SurtaxGrading;
import com.finlab.tax.dto.SurtaxTaskDto;
import com.finlab.tax.infra.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 纳税申报实训（S7e 附加税费）实现。
 *
 * <p>白盒计税/判分委托纯 Java {@link SurtaxCalculation}/{@link SurtaxGrading}；计提（借 6403 / 贷 2221）与
 * 缴款（借 2221 / 贷 1002 挂 C06）均复用 {@link AccountingService#postVoucher}。
 * 红线：账套隔离、判分/过账幂等、Money/BigDecimal、AI 不计分。
 */
@Service
public class SurtaxServiceImpl implements SurtaxService {

    private static final String SURTAX_EXPENSE_ACCOUNT = "6403"; // 税金及附加
    private static final String TAX_PAYABLE_ACCOUNT = "2221";    // 应交税费
    private static final String BANK_ACCOUNT = "1002";           // 银行存款
    private static final String TAX_PAYMENT_CASHFLOW_CODE = "C06"; // 支付的各项税费

    private final SurtaxTaskMapper taskMapper;
    private final SurtaxSubmissionMapper submissionMapper;
    private final SurtaxSubmissionAnswerMapper answerMapper;
    private final AccountingService accountingService;
    private final CatalogService catalogService;

    public SurtaxServiceImpl(SurtaxTaskMapper taskMapper, SurtaxSubmissionMapper submissionMapper,
                             SurtaxSubmissionAnswerMapper answerMapper,
                             AccountingService accountingService, CatalogService catalogService) {
        this.taskMapper = taskMapper;
        this.submissionMapper = submissionMapper;
        this.answerMapper = answerMapper;
        this.accountingService = accountingService;
        this.catalogService = catalogService;
    }

    @Override
    @Transactional
    public Long createSurtaxTask(Long accountSetId, SurtaxTaskDto dto) {
        try {
            SurtaxCalculation.compute(toCase(dto));
        } catch (IllegalArgumentException ex) {
            throw new BusinessException("SURTAX_CASE_INVALID", ex.getMessage());
        }
        SurtaxResult r = SurtaxCalculation.compute(toCase(dto));
        SurtaxTaskPO task = new SurtaxTaskPO();
        task.setTenantId(CurrentContext.tenantId());
        task.setAccountSetId(accountSetId);
        task.setPeriod(dto.period());
        task.setTitle(dto.title());
        task.setMode(dto.mode() == null ? "PRACTICE" : dto.mode());
        task.setVatPaid(dto.vatPaid() == null ? BigDecimal.ZERO : dto.vatPaid().value());
        task.setUrbanRate(r.urbanRate());
        task.setEducationRate(r.educationRate());
        task.setLocalEducationRate(r.localEducationRate());
        task.setStatus("PENDING");
        task.setCreatedAt(LocalDateTime.now());
        taskMapper.insert(task);
        return task.getId();
    }

    @Override
    public SurtaxResultView standardAnswer(Long taskId) {
        SurtaxTaskPO task = requireTask(taskId);
        SurtaxResult r = SurtaxCalculation.compute(toCase(task));
        return new SurtaxResultView(r.vatPaid().value(), r.urbanRate(), r.educationRate(), r.localEducationRate(),
                r.urbanMaintenanceTax().value(), r.educationSurcharge().value(), r.localEducationSurcharge().value(),
                r.totalSurtax().value(), SurtaxGrading.expectedAnswers(r));
    }

    @Override
    @Transactional
    public SurtaxSubmitView submit(Long taskId, Map<String, BigDecimal> answer, String idempotencyKey) {
        SurtaxTaskPO task = requireTask(taskId);

        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            SurtaxSubmissionPO existing = submissionMapper.selectOne(Wrappers.<SurtaxSubmissionPO>lambdaQuery()
                    .eq(SurtaxSubmissionPO::getAccountSetId, task.getAccountSetId())
                    .eq(SurtaxSubmissionPO::getIdempotencyKey, idempotencyKey));
            if (existing != null) return buildSubmitView(stdOf(task), loadAnswers(existing.getId()));
        }

        var std = stdOf(task);
        var grade = SurtaxGrading.grade(std, answer);

        SurtaxSubmissionPO sub = new SurtaxSubmissionPO();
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
            SurtaxSubmissionAnswerPO a = new SurtaxSubmissionAnswerPO();
            a.setSubmissionId(sub.getId());
            a.setLineKey(k);
            a.setLineValue(v);
            answerMapper.insert(a);
        });

        if (!"PAID".equals(task.getStatus())) {
            task.setStatus("DECLARED");
            taskMapper.updateById(task);
        }
        return buildSubmitView(std, answer);
    }

    @Override
    @Transactional
    public PostingView accrue(Long taskId, String idempotencyKey) {
        SurtaxTaskPO task = requireTask(taskId);
        Money amount = SurtaxCalculation.compute(toCase(task)).totalSurtax();

        if (task.getAccrualVoucherId() != null)
            return new PostingView(task.getAccrualVoucherId(), amount.value(), task.getStatus(), true, false);
        if (amount.isZero())
            return new PostingView(null, amount.value(), task.getStatus(), false, true);

        // 计提：借 税金及附加 6403 / 贷 应交税费 2221（无现金科目，不挂现金流量项目）
        // 凭证号 = taskId%50000，与缴款号（+50000）分段隔离，避免同一任务两张凭证撞 uk_voucher_no
        Long voucherId = accountingService.postVoucher(new VoucherDto(
                task.getAccountSetId(), "记", (int) (taskId % 50000),
                YearMonth.parse(task.getPeriod()).atEndOfMonth(), 0, List.of(
                new VoucherEntryDto("计提附加税费", SURTAX_EXPENSE_ACCOUNT, amount, null),
                new VoucherEntryDto("计提附加税费", TAX_PAYABLE_ACCOUNT, null, amount))));

        task.setAccrualVoucherId(voucherId);
        task.setAccrualIdempotencyKey(idempotencyKey);
        taskMapper.updateById(task);
        return new PostingView(voucherId, amount.value(), task.getStatus(), false, false);
    }

    @Override
    @Transactional
    public PostingView payTax(Long taskId, String idempotencyKey) {
        SurtaxTaskPO task = requireTask(taskId);
        Money amount = SurtaxCalculation.compute(toCase(task)).totalSurtax();

        if (task.getPaymentVoucherId() != null)
            return new PostingView(task.getPaymentVoucherId(), amount.value(), task.getStatus(), true, false);
        if (amount.isZero()) {
            if ("PENDING".equals(task.getStatus())) {
                task.setStatus("DECLARED");
                taskMapper.updateById(task);
            }
            return new PostingView(null, amount.value(), task.getStatus(), false, true);
        }

        // 缴款：借 应交税费 2221 / 贷 银行存款 1002（挂 C06 现金流量项目）
        // 凭证号 = taskId%50000 + 50000，与计提号分段隔离
        Long voucherId = accountingService.postVoucher(new VoucherDto(
                task.getAccountSetId(), "记", (int) (taskId % 50000) + 50000,
                YearMonth.parse(task.getPeriod()).atEndOfMonth(), 0, List.of(
                new VoucherEntryDto("缴纳附加税费", TAX_PAYABLE_ACCOUNT, amount, null),
                new VoucherEntryDto("缴纳附加税费", BANK_ACCOUNT, null, amount, null, taxPaymentCashFlowItemId()))));

        task.setPaymentVoucherId(voucherId);
        task.setPaymentIdempotencyKey(idempotencyKey);
        task.setStatus("PAID");
        taskMapper.updateById(task);
        return new PostingView(voucherId, amount.value(), "PAID", false, false);
    }

    // ---- 内部 ----

    private Long taxPaymentCashFlowItemId() {
        for (CashFlowItemView c : catalogService.cashFlowItems())
            if (TAX_PAYMENT_CASHFLOW_CODE.equals(c.code())) return c.id();
        throw new BusinessException("CASHFLOW_ITEM_NOT_FOUND", "现金流量项目缺失：" + TAX_PAYMENT_CASHFLOW_CODE);
    }

    private List<SurtaxGrading.StandardLine> stdOf(SurtaxTaskPO task) {
        return SurtaxGrading.defaultStandard(SurtaxCalculation.compute(toCase(task)));
    }

    private SurtaxSubmitView buildSubmitView(List<SurtaxGrading.StandardLine> std, Map<String, BigDecimal> answer) {
        var grade = SurtaxGrading.grade(std, answer);
        Map<String, SurtaxGrading.LineResult> byKey = new LinkedHashMap<>();
        grade.lines().forEach(l -> byKey.put(l.key(), l));
        List<LineView> lines = new ArrayList<>();
        for (SurtaxGrading.StandardLine sl : std) {
            var lr = byKey.get(sl.key());
            BigDecimal ans = answer == null ? null : answer.get(sl.key());
            lines.add(new LineView(sl.key(), sl.expected(), ans, sl.weight(), lr.earned(), lr.status()));
        }
        return new SurtaxSubmitView(grade.score(), grade.earnedWeight(), grade.totalWeight(), lines);
    }

    private Map<String, BigDecimal> loadAnswers(Long submissionId) {
        Map<String, BigDecimal> m = new LinkedHashMap<>();
        answerMapper.selectList(Wrappers.<SurtaxSubmissionAnswerPO>lambdaQuery()
                        .eq(SurtaxSubmissionAnswerPO::getSubmissionId, submissionId))
                .forEach(a -> m.put(a.getLineKey(), a.getLineValue()));
        return m;
    }

    private SurtaxTaskPO requireTask(Long taskId) {
        SurtaxTaskPO task = taskMapper.selectById(taskId);
        if (task == null) throw new BusinessException("SURTAX_TASK_NOT_FOUND", "附加税费申报题不存在：" + taskId);
        return task;
    }

    private SurtaxCase toCase(SurtaxTaskPO task) {
        return new SurtaxCase(new Money(task.getVatPaid()), task.getUrbanRate(),
                task.getEducationRate(), task.getLocalEducationRate());
    }

    private SurtaxCase toCase(SurtaxTaskDto dto) {
        return new SurtaxCase(dto.vatPaid(), dto.urbanRate(), dto.educationRate(), dto.localEducationRate());
    }
}
