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
import com.finlab.tax.domain.IitCalculation;
import com.finlab.tax.domain.IitCalculation.IitCase;
import com.finlab.tax.domain.IitCalculation.IitResult;
import com.finlab.tax.domain.IitGrading;
import com.finlab.tax.dto.IitTaskDto;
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
 * 纳税申报实训（S7d 个人所得税·工资薪金）实现。
 *
 * <p>白盒计税/判分委托纯 Java {@link IitCalculation}/{@link IitGrading}；缴款过账复用
 * {@link AccountingService#postVoucher}（借 2221 / 贷 1002 挂 C06）。红线：账套隔离、判分/缴款幂等、Money/BigDecimal、AI 不计分。
 */
@Service
public class IitServiceImpl implements IitService {

    private static final String TAX_PAYABLE_ACCOUNT = "2221"; // 应交税费
    private static final String BANK_ACCOUNT = "1002";        // 银行存款
    private static final String TAX_PAYMENT_CASHFLOW_CODE = "C06"; // 支付的各项税费

    private final IitTaskMapper taskMapper;
    private final IitSubmissionMapper submissionMapper;
    private final IitSubmissionAnswerMapper answerMapper;
    private final AccountingService accountingService;
    private final CatalogService catalogService;

    public IitServiceImpl(IitTaskMapper taskMapper, IitSubmissionMapper submissionMapper,
                          IitSubmissionAnswerMapper answerMapper,
                          AccountingService accountingService, CatalogService catalogService) {
        this.taskMapper = taskMapper;
        this.submissionMapper = submissionMapper;
        this.answerMapper = answerMapper;
        this.accountingService = accountingService;
        this.catalogService = catalogService;
    }

    @Override
    @Transactional
    public Long createIitTask(Long accountSetId, IitTaskDto dto) {
        try {
            IitCalculation.compute(toCase(dto));
        } catch (IllegalArgumentException ex) {
            throw new BusinessException("IIT_CASE_INVALID", ex.getMessage());
        }
        Money threshold = dto.threshold() == null ? IitCalculation.STANDARD_THRESHOLD : dto.threshold();
        IitTaskPO task = new IitTaskPO();
        task.setTenantId(CurrentContext.tenantId());
        task.setAccountSetId(accountSetId);
        task.setPeriod(dto.period());
        task.setTitle(dto.title());
        task.setMode(dto.mode() == null ? "PRACTICE" : dto.mode());
        task.setGrossSalary(dto.grossSalary().value());
        task.setThreshold(threshold.value());
        task.setSpecialDeduction(nz(dto.specialDeduction()).value());
        task.setSpecialAdditionalDeduction(nz(dto.specialAdditionalDeduction()).value());
        task.setOtherDeduction(nz(dto.otherDeduction()).value());
        task.setStatus("PENDING");
        task.setCreatedAt(LocalDateTime.now());
        taskMapper.insert(task);
        return task.getId();
    }

    @Override
    public IitResultView standardAnswer(Long taskId) {
        IitTaskPO task = requireTask(taskId);
        IitResult r = IitCalculation.compute(toCase(task));
        return new IitResultView(r.grossSalary().value(), r.totalDeduction().value(), r.taxableIncome().value(),
                r.taxRate(), r.quickDeduction().value(), r.taxPayable().value(), IitGrading.expectedAnswers(r));
    }

    @Override
    @Transactional
    public IitSubmitView submit(Long taskId, Map<String, BigDecimal> answer, String idempotencyKey) {
        IitTaskPO task = requireTask(taskId);

        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            IitSubmissionPO existing = submissionMapper.selectOne(Wrappers.<IitSubmissionPO>lambdaQuery()
                    .eq(IitSubmissionPO::getAccountSetId, task.getAccountSetId())
                    .eq(IitSubmissionPO::getIdempotencyKey, idempotencyKey));
            if (existing != null) return buildSubmitView(stdOf(task), loadAnswers(existing.getId()));
        }

        var std = stdOf(task);
        var grade = IitGrading.grade(std, answer);

        IitSubmissionPO sub = new IitSubmissionPO();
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
            IitSubmissionAnswerPO a = new IitSubmissionAnswerPO();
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
    public IitPaymentView payTax(Long taskId, String idempotencyKey) {
        IitTaskPO task = requireTask(taskId);
        Money amount = IitCalculation.compute(toCase(task)).taxPayable();

        if (task.getPaymentVoucherId() != null)
            return new IitPaymentView(task.getPaymentVoucherId(), amount.value(), task.getStatus(), true, false);

        if (amount.isZero()) {
            if ("PENDING".equals(task.getStatus())) {
                task.setStatus("DECLARED");
                taskMapper.updateById(task);
            }
            return new IitPaymentView(null, amount.value(), task.getStatus(), false, true);
        }

        Long voucherId = accountingService.postVoucher(new VoucherDto(
                task.getAccountSetId(), "记", (int) (taskId % 100000),
                YearMonth.parse(task.getPeriod()).atEndOfMonth(), 0, List.of(
                new VoucherEntryDto("代扣代缴个人所得税", TAX_PAYABLE_ACCOUNT, amount, null),
                new VoucherEntryDto("代扣代缴个人所得税", BANK_ACCOUNT, null, amount, null, taxPaymentCashFlowItemId()))));

        task.setPaymentVoucherId(voucherId);
        task.setPaymentIdempotencyKey(idempotencyKey);
        task.setStatus("PAID");
        taskMapper.updateById(task);
        return new IitPaymentView(voucherId, amount.value(), "PAID", false, false);
    }

    // ---- 内部 ----

    private Long taxPaymentCashFlowItemId() {
        for (CashFlowItemView c : catalogService.cashFlowItems())
            if (TAX_PAYMENT_CASHFLOW_CODE.equals(c.code())) return c.id();
        throw new BusinessException("CASHFLOW_ITEM_NOT_FOUND", "现金流量项目缺失：" + TAX_PAYMENT_CASHFLOW_CODE);
    }

    private List<IitGrading.StandardLine> stdOf(IitTaskPO task) {
        return IitGrading.defaultStandard(IitCalculation.compute(toCase(task)));
    }

    private IitSubmitView buildSubmitView(List<IitGrading.StandardLine> std, Map<String, BigDecimal> answer) {
        var grade = IitGrading.grade(std, answer);
        Map<String, IitGrading.LineResult> byKey = new LinkedHashMap<>();
        grade.lines().forEach(l -> byKey.put(l.key(), l));
        List<LineView> lines = new ArrayList<>();
        for (IitGrading.StandardLine sl : std) {
            var lr = byKey.get(sl.key());
            BigDecimal ans = answer == null ? null : answer.get(sl.key());
            lines.add(new LineView(sl.key(), sl.expected(), ans, sl.weight(), lr.earned(), lr.status()));
        }
        return new IitSubmitView(grade.score(), grade.earnedWeight(), grade.totalWeight(), lines);
    }

    private Map<String, BigDecimal> loadAnswers(Long submissionId) {
        Map<String, BigDecimal> m = new LinkedHashMap<>();
        answerMapper.selectList(Wrappers.<IitSubmissionAnswerPO>lambdaQuery()
                        .eq(IitSubmissionAnswerPO::getSubmissionId, submissionId))
                .forEach(a -> m.put(a.getLineKey(), a.getLineValue()));
        return m;
    }

    private IitTaskPO requireTask(Long taskId) {
        IitTaskPO task = taskMapper.selectById(taskId);
        if (task == null) throw new BusinessException("IIT_TASK_NOT_FOUND", "个人所得税申报题不存在：" + taskId);
        return task;
    }

    private IitCase toCase(IitTaskPO task) {
        return new IitCase(new Money(task.getGrossSalary()), new Money(task.getThreshold()),
                new Money(task.getSpecialDeduction()), new Money(task.getSpecialAdditionalDeduction()),
                new Money(task.getOtherDeduction()));
    }

    private IitCase toCase(IitTaskDto dto) {
        return new IitCase(dto.grossSalary(), dto.threshold(), dto.specialDeduction(),
                dto.specialAdditionalDeduction(), dto.otherDeduction());
    }

    private static Money nz(Money m) { return m == null ? Money.ZERO : m; }
}
