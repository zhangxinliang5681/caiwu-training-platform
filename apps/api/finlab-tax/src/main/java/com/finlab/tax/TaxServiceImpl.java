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
import com.finlab.tax.domain.VatCalculation;
import com.finlab.tax.domain.VatCalculation.InputLine;
import com.finlab.tax.domain.VatCalculation.SalesLine;
import com.finlab.tax.domain.VatCalculation.TaxpayerType;
import com.finlab.tax.domain.VatCalculation.VatCase;
import com.finlab.tax.domain.VatCalculation.VatResult;
import com.finlab.tax.domain.VatFilingGrading;
import com.finlab.tax.dto.VatInputLineDto;
import com.finlab.tax.dto.VatSalesLineDto;
import com.finlab.tax.dto.VatTaskDto;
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
 * 纳税申报实训（S7a 增值税）实现。
 *
 * <p>白盒计税/判分委托纯 Java {@link VatCalculation}/{@link VatFilingGrading}（同引擎既算标答又判学生，零口径漂移）；
 * 缴款过账复用 {@link AccountingService#postVoucher} 走 S1 凭证引擎落账。
 * 红线：账套隔离（tenant 取 {@link CurrentContext}）、判分/缴款幂等、金额 {@link Money}/BigDecimal、AI 不计分。
 */
@Service
public class TaxServiceImpl implements TaxService {

    private static final String TAX_PAYABLE_ACCOUNT = "2221"; // 应交税费
    private static final String BANK_ACCOUNT = "1002";        // 银行存款
    private static final String TAX_PAYMENT_CASHFLOW_CODE = "C06"; // 支付的各项税费

    private final VatTaskMapper taskMapper;
    private final VatTaskSalesMapper salesMapper;
    private final VatTaskInputMapper inputMapper;
    private final VatSubmissionMapper submissionMapper;
    private final VatSubmissionAnswerMapper answerMapper;
    private final AccountingService accountingService;
    private final CatalogService catalogService;

    public TaxServiceImpl(VatTaskMapper taskMapper, VatTaskSalesMapper salesMapper, VatTaskInputMapper inputMapper,
                          VatSubmissionMapper submissionMapper, VatSubmissionAnswerMapper answerMapper,
                          AccountingService accountingService, CatalogService catalogService) {
        this.taskMapper = taskMapper;
        this.salesMapper = salesMapper;
        this.inputMapper = inputMapper;
        this.submissionMapper = submissionMapper;
        this.answerMapper = answerMapper;
        this.accountingService = accountingService;
        this.catalogService = catalogService;
    }

    @Override
    @Transactional
    public Long createVatTask(Long accountSetId, VatTaskDto dto) {
        if (dto.sales() == null || dto.sales().isEmpty())
            throw new BusinessException("VAT_CASE_INVALID", "增值税申报题至少需要一行销项");
        TaxpayerType type = TaxpayerType.of(dto.taxpayerType());
        Money priorCredit = dto.priorCredit() == null ? Money.ZERO : dto.priorCredit();
        // 建题即用引擎校验参数合法（负值/空值等），不合法快速失败
        try {
            VatCalculation.compute(buildCase(type, dto.sales(), dto.inputs(), priorCredit));
        } catch (IllegalArgumentException ex) {
            throw new BusinessException("VAT_CASE_INVALID", ex.getMessage());
        }

        VatTaskPO task = new VatTaskPO();
        task.setTenantId(CurrentContext.tenantId());
        task.setAccountSetId(accountSetId);
        task.setPeriod(dto.period());
        task.setTitle(dto.title());
        task.setTaxpayerType(type.name());
        task.setMode(dto.mode() == null ? "PRACTICE" : dto.mode());
        task.setPriorCredit(priorCredit.value());
        task.setStatus("PENDING");
        task.setCreatedAt(LocalDateTime.now());
        taskMapper.insert(task);

        int seq = 0;
        for (VatSalesLineDto s : dto.sales()) {
            VatTaskSalesPO po = new VatTaskSalesPO();
            po.setTenantId(CurrentContext.tenantId());
            po.setTaskId(task.getId());
            po.setSeq(seq++);
            po.setName(s.name() == null ? "" : s.name());
            po.setExclAmount(s.exclAmount().value());
            po.setRate(s.rate());
            salesMapper.insert(po);
        }
        if (type == TaxpayerType.GENERAL && dto.inputs() != null) {
            seq = 0;
            for (VatInputLineDto in : dto.inputs()) {
                VatTaskInputPO po = new VatTaskInputPO();
                po.setTenantId(CurrentContext.tenantId());
                po.setTaskId(task.getId());
                po.setSeq(seq++);
                po.setName(in.name() == null ? "" : in.name());
                po.setDeductibleVat(in.deductibleVat().value());
                inputMapper.insert(po);
            }
        }
        return task.getId();
    }

    @Override
    public VatResultView standardAnswer(Long taskId) {
        VatTaskPO task = requireTask(taskId);
        TaxpayerType type = TaxpayerType.of(task.getTaxpayerType());
        VatResult r = VatCalculation.compute(buildCase(task));
        return new VatResultView(type.name(), r.outputVat().value(), r.inputVat().value(),
                r.priorCredit().value(), r.taxPayable().value(), r.endingCredit().value(),
                r.salesTotal().value(), VatFilingGrading.expectedAnswers(r, type));
    }

    @Override
    @Transactional
    public VatSubmitView submit(Long taskId, Map<String, BigDecimal> answer, String idempotencyKey) {
        VatTaskPO task = requireTask(taskId);
        TaxpayerType type = TaxpayerType.of(task.getTaxpayerType());

        // 幂等：命中已落作答则用其存档答值重新判分（确定性，结果一致），不重复落库
        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            VatSubmissionPO existing = submissionMapper.selectOne(Wrappers.<VatSubmissionPO>lambdaQuery()
                    .eq(VatSubmissionPO::getAccountSetId, task.getAccountSetId())
                    .eq(VatSubmissionPO::getIdempotencyKey, idempotencyKey));
            if (existing != null) return buildSubmitView(stdOf(task, type), loadAnswers(existing.getId()));
        }

        var std = stdOf(task, type);
        var grade = VatFilingGrading.grade(std, answer);

        VatSubmissionPO sub = new VatSubmissionPO();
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
            VatSubmissionAnswerPO a = new VatSubmissionAnswerPO();
            a.setSubmissionId(sub.getId());
            a.setLineKey(k);
            a.setLineValue(v);
            answerMapper.insert(a);
        });

        // 申报：状态从 PENDING 推进到 DECLARED（已缴款的不回退）
        if (!"PAID".equals(task.getStatus())) {
            task.setStatus("DECLARED");
            taskMapper.updateById(task);
        }
        return buildSubmitView(std, answer);
    }

    @Override
    @Transactional
    public VatPaymentView payTax(Long taskId, String idempotencyKey) {
        VatTaskPO task = requireTask(taskId);
        VatResult r = VatCalculation.compute(buildCase(task));
        Money amount = r.taxPayable();

        // 幂等：已缴款直接返回原凭证，不重复过账（守红线）
        if (task.getPaymentVoucherId() != null)
            return new VatPaymentView(task.getPaymentVoucherId(), amount.value(), task.getStatus(), true, false);

        // 应纳税额为 0（留抵/无税）：不缴款，停在 DECLARED 终态
        if (amount.isZero()) {
            if ("PENDING".equals(task.getStatus())) {
                task.setStatus("DECLARED");
                taskMapper.updateById(task);
            }
            return new VatPaymentView(null, amount.value(), task.getStatus(), false, true);
        }

        Long voucherId = accountingService.postVoucher(new VoucherDto(
                task.getAccountSetId(), "记", (int) (taskId % 100000),
                YearMonth.parse(task.getPeriod()).atEndOfMonth(), 0, List.of(
                new VoucherEntryDto("缴纳增值税", TAX_PAYABLE_ACCOUNT, amount, null),
                new VoucherEntryDto("缴纳增值税", BANK_ACCOUNT, null, amount, null, taxPaymentCashFlowItemId()))));

        task.setPaymentVoucherId(voucherId);
        task.setPaymentIdempotencyKey(idempotencyKey);
        task.setStatus("PAID");
        taskMapper.updateById(task);
        return new VatPaymentView(voucherId, amount.value(), "PAID", false, false);
    }

    // ---- 内部 ----

    /** 解析现金流量项目「支付的各项税费」(C06) 的 id（平台字典）。 */
    private Long taxPaymentCashFlowItemId() {
        for (CashFlowItemView c : catalogService.cashFlowItems())
            if (TAX_PAYMENT_CASHFLOW_CODE.equals(c.code())) return c.id();
        throw new BusinessException("CASHFLOW_ITEM_NOT_FOUND", "现金流量项目缺失：" + TAX_PAYMENT_CASHFLOW_CODE);
    }

    private List<VatFilingGrading.StandardLine> stdOf(VatTaskPO task, TaxpayerType type) {
        return VatFilingGrading.defaultStandard(VatCalculation.compute(buildCase(task)), type);
    }

    private VatSubmitView buildSubmitView(List<VatFilingGrading.StandardLine> std, Map<String, BigDecimal> answer) {
        var grade = VatFilingGrading.grade(std, answer);
        Map<String, VatFilingGrading.LineResult> byKey = new LinkedHashMap<>();
        grade.lines().forEach(l -> byKey.put(l.key(), l));
        List<LineView> lines = new ArrayList<>();
        for (VatFilingGrading.StandardLine sl : std) {
            var lr = byKey.get(sl.key());
            BigDecimal ans = answer == null ? null : answer.get(sl.key());
            lines.add(new LineView(sl.key(), sl.expected(), ans, sl.weight(), lr.earned(), lr.status()));
        }
        return new VatSubmitView(grade.score(), grade.earnedWeight(), grade.totalWeight(), lines);
    }

    @Override
    public VatTaskView getVatTask(Long taskId) {
        VatTaskPO task = requireTask(taskId);
        List<SalesLineView> sales = new ArrayList<>();
        salesMapper.selectList(Wrappers.<VatTaskSalesPO>lambdaQuery()
                        .eq(VatTaskSalesPO::getTaskId, taskId)
                        .orderByAsc(VatTaskSalesPO::getSeq).orderByAsc(VatTaskSalesPO::getId))
                .forEach(s -> sales.add(new SalesLineView(s.getName(), s.getExclAmount(), s.getRate())));
        List<InputLineView> inputs = new ArrayList<>();
        inputMapper.selectList(Wrappers.<VatTaskInputPO>lambdaQuery()
                        .eq(VatTaskInputPO::getTaskId, taskId)
                        .orderByAsc(VatTaskInputPO::getSeq).orderByAsc(VatTaskInputPO::getId))
                .forEach(in -> inputs.add(new InputLineView(in.getName(), in.getDeductibleVat())));
        return new VatTaskView(task.getPeriod(), task.getTitle(), task.getTaxpayerType(), task.getMode(),
                sales, inputs, task.getPriorCredit());
    }

    @Override
    public BigDecimal latestVatScore(Long accountSetId, String period) {
        List<Long> taskIds = taskMapper.selectList(Wrappers.<VatTaskPO>lambdaQuery()
                        .eq(VatTaskPO::getAccountSetId, accountSetId).eq(VatTaskPO::getPeriod, period))
                .stream().map(VatTaskPO::getId).toList();
        if (taskIds.isEmpty()) return null;
        VatSubmissionPO sub = submissionMapper.selectOne(Wrappers.<VatSubmissionPO>lambdaQuery()
                .in(VatSubmissionPO::getTaskId, taskIds)
                .orderByDesc(VatSubmissionPO::getId).last("limit 1"));
        return sub == null ? null : sub.getScore();
    }

    private Map<String, BigDecimal> loadAnswers(Long submissionId) {
        Map<String, BigDecimal> m = new LinkedHashMap<>();
        answerMapper.selectList(Wrappers.<VatSubmissionAnswerPO>lambdaQuery()
                        .eq(VatSubmissionAnswerPO::getSubmissionId, submissionId))
                .forEach(a -> m.put(a.getLineKey(), a.getLineValue()));
        return m;
    }

    private VatTaskPO requireTask(Long taskId) {
        VatTaskPO task = taskMapper.selectById(taskId);
        if (task == null) throw new BusinessException("VAT_TASK_NOT_FOUND", "增值税申报题不存在：" + taskId);
        return task;
    }

    private VatCase buildCase(VatTaskPO task) {
        TaxpayerType type = TaxpayerType.of(task.getTaxpayerType());
        List<SalesLine> sales = new ArrayList<>();
        salesMapper.selectList(Wrappers.<VatTaskSalesPO>lambdaQuery()
                        .eq(VatTaskSalesPO::getTaskId, task.getId())
                        .orderByAsc(VatTaskSalesPO::getSeq).orderByAsc(VatTaskSalesPO::getId))
                .forEach(s -> sales.add(new SalesLine(new Money(s.getExclAmount()), s.getRate())));
        List<InputLine> inputs = new ArrayList<>();
        inputMapper.selectList(Wrappers.<VatTaskInputPO>lambdaQuery()
                        .eq(VatTaskInputPO::getTaskId, task.getId())
                        .orderByAsc(VatTaskInputPO::getSeq).orderByAsc(VatTaskInputPO::getId))
                .forEach(in -> inputs.add(new InputLine(new Money(in.getDeductibleVat()))));
        return new VatCase(type, sales, inputs, new Money(task.getPriorCredit()));
    }

    private VatCase buildCase(TaxpayerType type, List<VatSalesLineDto> sales,
                             List<VatInputLineDto> inputs, Money priorCredit) {
        List<SalesLine> s = new ArrayList<>();
        if (sales != null) for (VatSalesLineDto x : sales) s.add(new SalesLine(x.exclAmount(), x.rate()));
        List<InputLine> in = new ArrayList<>();
        if (inputs != null) for (VatInputLineDto x : inputs) in.add(new InputLine(x.deductibleVat()));
        return new VatCase(type, s, in, priorCredit);
    }
}
