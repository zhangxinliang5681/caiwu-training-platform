package com.finlab.tax;

import com.finlab.tax.dto.CitTaskDto;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 纳税申报实训（S7c 企业所得税）契约：建题 + 引擎算标准答案 + 学生申报作答确定性判分 + 缴款过账（完税闭环）。
 *
 * <p>白盒计税/判分在 {@code com.finlab.tax.domain} 的 {@code CitCalculation}/{@code CitGrading}（同引擎双用，零口径漂移）；
 * 缴款过账复用 {@code AccountingService#postVoucher}（借 2221 应交税费 / 贷 1002 银行存款，挂 C06「支付的各项税费」）。
 * 红线：账套隔离、计税/判分确定性、AI 不计分、缴款幂等、金额 BigDecimal。S7c 手工录入轨（账上取数留后续）。
 */
public interface CitService {

    /** 建一道企业所得税申报题（利润总额 + 纳税调整 + 税率），返回任务 id。 */
    Long createCitTask(Long accountSetId, CitTaskDto dto);

    /** 引擎算标准答案（逐环节）——教师复核草稿 / 判分基准。 */
    CitResultView standardAnswer(Long taskId);

    /**
     * 学生提交申报作答（键→数值）做确定性逐环节判分并落库；状态推进至 DECLARED。幂等。
     */
    CitSubmitView submit(Long taskId, Map<String, BigDecimal> answer, String idempotencyKey);

    /**
     * 缴款过账（借 2221 应交税费 / 贷 1002 银行存款，金额=应纳所得税额，挂 C06），状态推进至 PAID。
     * 应纳税额=0（亏损/无税）不缴款，停 DECLARED 终态。幂等：已缴款返回原凭证。
     */
    CitPaymentView payTax(Long taskId, String idempotencyKey);

    /** 标准答案/计税结果视图。expectedAnswers 逐环节键→值（TAXABLE_INCOME / TAX_PAYABLE）。 */
    record CitResultView(BigDecimal profitTotal, BigDecimal adjustIncrease, BigDecimal adjustDecrease,
                         BigDecimal taxableIncome, BigDecimal taxRate, BigDecimal taxPayable,
                         Map<String, BigDecimal> expectedAnswers) {}

    /** 单环节判分明细。status：CORRECT/WRONG/MISSING。 */
    record LineView(String key, BigDecimal expected, BigDecimal answer, int weight, int earned, String status) {}

    /** 判分结果视图。 */
    record CitSubmitView(BigDecimal score, int earnedWeight, int totalWeight, List<LineView> lines) {}

    /** 缴款结果视图。alreadyPaid=true 命中幂等；noTaxDue=true 应纳税额为 0 无需缴款。 */
    record CitPaymentView(Long voucherId, BigDecimal amount, String filingStatus,
                          boolean alreadyPaid, boolean noTaxDue) {}
}
