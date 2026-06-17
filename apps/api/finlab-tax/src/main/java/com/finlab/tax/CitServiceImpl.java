package com.finlab.tax;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.finlab.accounting.api.AccountingService;
import com.finlab.accounting.api.CatalogService;
import com.finlab.accounting.api.ReportingService;
import com.finlab.accounting.api.dto.CashFlowItemView;
import com.finlab.accounting.api.dto.VoucherDto;
import com.finlab.accounting.api.dto.VoucherEntryDto;
import com.finlab.common.BusinessException;
import com.finlab.common.CurrentContext;
import com.finlab.common.Money;
import com.finlab.tax.domain.CitCalculation;
import com.finlab.tax.domain.CitCalculation.CitCase;
import com.finlab.tax.domain.CitCalculation.CitResult;
import com.finlab.tax.domain.CitGrading;
import com.finlab.tax.dto.CitTaskDto;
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
 * 纳税申报实训（S7c 企业所得税）实现。
 *
 * <p>白盒计税/判分委托纯 Java {@link CitCalculation}/{@link CitGrading}；缴款过账复用
 * {@link AccountingService#postVoucher}（借 2221 / 贷 1002 挂 C06）。红线：账套隔离、判分/缴款幂等、Money/BigDecimal、AI 不计分。
 */
@Service
public class CitServiceImpl implements CitService {

    private static final String TAX_PAYABLE_ACCOUNT = "2221"; // 应交税费
    private static final String BANK_ACCOUNT = "1002";        // 银行存款
    private static final String TAX_PAYMENT_CASHFLOW_CODE = "C06"; // 支付的各项税费

    private final CitTaskMapper taskMapper;
    private final CitSubmissionMapper submissionMapper;
    private final CitSubmissionAnswerMapper answerMapper;
    private final AccountingService accountingService;
    private final CatalogService catalogService;
    private final ReportingService reportingService;

    public CitServiceImpl(CitTaskMapper taskMapper, CitSubmissionMapper submissionMapper,
                          CitSubmissionAnswerMapper answerMapper,
                          AccountingService accountingService, CatalogService catalogService,
                          ReportingService reportingService) {
        this.taskMapper = taskMapper;
        this.submissionMapper = submissionMapper;
        this.answerMapper = answerMapper;
        this.accountingService = accountingService;
        this.catalogService = catalogService;
        this.reportingService = reportingService;
    }

    @Override
    @Transactional
    public Long createCitTask(Long accountSetId, CitTaskDto dto) {
        // 账上取数（双轨第二轨）：利润总额取自利润表 netProfit；手工录入则用 dto.profitTotal
        Money profitTotal = "LEDGER".equals(dto.dataSource())
                ? reportingService.incomeStatement(accountSetId, dto.period()).netProfit()
                : (dto.profitTotal() == null ? Money.ZERO : dto.profitTotal());
        try {
            CitCalculation.compute(buildCase(profitTotal, dto.adjustIncrease(), dto.adjustDecrease(), dto.taxRate()));
        } catch (IllegalArgumentException ex) {
            throw new BusinessException("CIT_CASE_INVALID", ex.getMessage());
        }
        CitTaskPO task = new CitTaskPO();
        task.setTenantId(CurrentContext.tenantId());
        task.setAccountSetId(accountSetId);
        task.setPeriod(dto.period());
        task.setTitle(dto.title());
        task.setMode(dto.mode() == null ? "PRACTICE" : dto.mode());
        task.setProfitTotal(profitTotal.value());
        task.setAdjustIncrease(dto.adjustIncrease() == null ? BigDecimal.ZERO : dto.adjustIncrease().value());
        task.setAdjustDecrease(dto.adjustDecrease() == null ? BigDecimal.ZERO : dto.adjustDecrease().value());
        task.setTaxRate(dto.taxRate() == null ? CitCalculation.STANDARD_RATE : dto.taxRate());
        task.setStatus("PENDING");
        task.setCreatedAt(LocalDateTime.now());
        taskMapper.insert(task);
        return task.getId();
    }

    @Override
    public CitResultView standardAnswer(Long taskId) {
        CitTaskPO task = requireTask(taskId);
        CitResult r = CitCalculation.compute(buildCase(task));
        return new CitResultView(r.profitTotal().value(), r.adjustIncrease().value(), r.adjustDecrease().value(),
                r.taxableIncome().value(), r.taxRate(), r.taxPayable().value(), CitGrading.expectedAnswers(r));
    }

    @Override
    @Transactional
    public CitSubmitView submit(Long taskId, Map<String, BigDecimal> answer, String idempotencyKey) {
        CitTaskPO task = requireTask(taskId);

        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            CitSubmissionPO existing = submissionMapper.selectOne(Wrappers.<CitSubmissionPO>lambdaQuery()
                    .eq(CitSubmissionPO::getAccountSetId, task.getAccountSetId())
                    .eq(CitSubmissionPO::getIdempotencyKey, idempotencyKey));
            if (existing != null) return buildSubmitView(stdOf(task), loadAnswers(existing.getId()));
        }

        var std = stdOf(task);
        var grade = CitGrading.grade(std, answer);

        CitSubmissionPO sub = new CitSubmissionPO();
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
            CitSubmissionAnswerPO a = new CitSubmissionAnswerPO();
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
    public CitPaymentView payTax(Long taskId, String idempotencyKey) {
        CitTaskPO task = requireTask(taskId);
        Money amount = CitCalculation.compute(buildCase(task)).taxPayable();

        if (task.getPaymentVoucherId() != null)
            return new CitPaymentView(task.getPaymentVoucherId(), amount.value(), task.getStatus(), true, false);

        if (amount.isZero()) {
            if ("PENDING".equals(task.getStatus())) {
                task.setStatus("DECLARED");
                taskMapper.updateById(task);
            }
            return new CitPaymentView(null, amount.value(), task.getStatus(), false, true);
        }

        Long voucherId = accountingService.postVoucher(new VoucherDto(
                task.getAccountSetId(), "记", (int) (taskId % 100000),
                YearMonth.parse(task.getPeriod()).atEndOfMonth(), 0, List.of(
                new VoucherEntryDto("缴纳企业所得税", TAX_PAYABLE_ACCOUNT, amount, null),
                new VoucherEntryDto("缴纳企业所得税", BANK_ACCOUNT, null, amount, null, taxPaymentCashFlowItemId()))));

        task.setPaymentVoucherId(voucherId);
        task.setPaymentIdempotencyKey(idempotencyKey);
        task.setStatus("PAID");
        taskMapper.updateById(task);
        return new CitPaymentView(voucherId, amount.value(), "PAID", false, false);
    }

    // ---- 内部 ----

    private Long taxPaymentCashFlowItemId() {
        for (CashFlowItemView c : catalogService.cashFlowItems())
            if (TAX_PAYMENT_CASHFLOW_CODE.equals(c.code())) return c.id();
        throw new BusinessException("CASHFLOW_ITEM_NOT_FOUND", "现金流量项目缺失：" + TAX_PAYMENT_CASHFLOW_CODE);
    }

    private List<CitGrading.StandardLine> stdOf(CitTaskPO task) {
        return CitGrading.defaultStandard(CitCalculation.compute(buildCase(task)));
    }

    private CitSubmitView buildSubmitView(List<CitGrading.StandardLine> std, Map<String, BigDecimal> answer) {
        var grade = CitGrading.grade(std, answer);
        Map<String, CitGrading.LineResult> byKey = new LinkedHashMap<>();
        grade.lines().forEach(l -> byKey.put(l.key(), l));
        List<LineView> lines = new ArrayList<>();
        for (CitGrading.StandardLine sl : std) {
            var lr = byKey.get(sl.key());
            BigDecimal ans = answer == null ? null : answer.get(sl.key());
            lines.add(new LineView(sl.key(), sl.expected(), ans, sl.weight(), lr.earned(), lr.status()));
        }
        return new CitSubmitView(grade.score(), grade.earnedWeight(), grade.totalWeight(), lines);
    }

    private Map<String, BigDecimal> loadAnswers(Long submissionId) {
        Map<String, BigDecimal> m = new LinkedHashMap<>();
        answerMapper.selectList(Wrappers.<CitSubmissionAnswerPO>lambdaQuery()
                        .eq(CitSubmissionAnswerPO::getSubmissionId, submissionId))
                .forEach(a -> m.put(a.getLineKey(), a.getLineValue()));
        return m;
    }

    private CitTaskPO requireTask(Long taskId) {
        CitTaskPO task = taskMapper.selectById(taskId);
        if (task == null) throw new BusinessException("CIT_TASK_NOT_FOUND", "企业所得税申报题不存在：" + taskId);
        return task;
    }

    private CitCase buildCase(CitTaskPO task) {
        return new CitCase(new Money(task.getProfitTotal()), new Money(task.getAdjustIncrease()),
                new Money(task.getAdjustDecrease()), task.getTaxRate());
    }

    private CitCase buildCase(Money profit, Money inc, Money dec, BigDecimal rate) {
        return new CitCase(profit == null ? Money.ZERO : profit, inc == null ? Money.ZERO : inc,
                dec == null ? Money.ZERO : dec, rate);
    }
}
