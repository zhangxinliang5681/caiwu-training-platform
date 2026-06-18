package com.finlab.tax;

import com.finlab.tax.dto.VatTaskDto;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 纳税申报实训（S7a 增值税）契约：建题 + 引擎算标准答案 + 学生申报作答确定性判分 + 缴款过账（完税闭环）。
 *
 * <p>白盒计税/判分在 {@code com.finlab.tax.domain} 的 {@code VatCalculation}/{@code VatFilingGrading}
 * （同引擎既算标答又判学生，零口径漂移）；缴款过账复用 {@code AccountingService#postVoucher} 走 S1 凭证引擎
 * （借 2221 应交税费 / 贷 1002 银行存款，挂 C06「支付的各项税费」现金流量项目）。
 * 红线：账套隔离、计税/判分确定性、AI 不计分、缴款幂等、金额 BigDecimal。取数走 accounting-api（S7a 手工录入，账上取数留后续）。
 */
public interface TaxService {

    /** 建一道增值税申报题（业务参数 + 纳税人类型 + 模式），返回任务 id。 */
    Long createVatTask(Long accountSetId, VatTaskDto dto);

    /** 引擎算标准答案（逐环节）——既是教师复核草稿，也是判分基准。 */
    VatResultView standardAnswer(Long taskId);

    /**
     * 学生提交申报作答（键→数值，键义见判分引擎）做确定性逐环节判分并落库；状态推进至 DECLARED。
     * 幂等：同账套同 idempotencyKey 重试直接返回首次结果，不重复落库。
     */
    VatSubmitView submit(Long taskId, Map<String, BigDecimal> answer, String idempotencyKey);

    /**
     * 缴款过账（借 2221 应交税费 / 贷 1002 银行存款，金额=本期应纳税额，挂 C06 现金流量项目），状态推进至 PAID。
     * 应纳税额=0（留抵/无税）不缴款，状态停在 DECLARED 终态。
     * 幂等：已缴款返回原凭证、不重复过账（守"已记账凭证不可直改"红线）。
     */
    VatPaymentView payTax(Long taskId, String idempotencyKey);

    /**
     * S8b-2 综合实训联动：读本账套+期间最新一次增值税申报判分得分（只读，不改账），供综合成绩按环节合成。
     * 该账套该期间未申报则返回 {@code null}（综合分按已完成环节权重归一）。
     */
    BigDecimal latestVatScore(Long accountSetId, String period);

    /** S11 教学组织：读增值税任务底稿（纳税人类型 + 销项/进项明细 + 上期留抵），供被指派学生在工作区看业务资料作答（不含标准答案）。 */
    VatTaskView getVatTask(Long taskId);

    /** 增值税任务底稿视图（业务资料，不含答案）。 */
    record VatTaskView(String period, String title, String taxpayerType, String mode,
                       List<SalesLineView> sales, List<InputLineView> inputs, BigDecimal priorCredit) {}
    record SalesLineView(String name, BigDecimal exclAmount, BigDecimal rate) {}
    record InputLineView(String name, BigDecimal deductibleVat) {}

    /** 标准答案/计税结果视图。taxpayerType=GENERAL/SMALL_SCALE；expectedAnswers 逐环节键→值。 */
    record VatResultView(String taxpayerType, BigDecimal outputVat, BigDecimal inputVat, BigDecimal priorCredit,
                         BigDecimal taxPayable, BigDecimal endingCredit, BigDecimal salesTotal,
                         Map<String, BigDecimal> expectedAnswers) {}

    /** 单环节判分明细。status：CORRECT/WRONG/MISSING。 */
    record LineView(String key, BigDecimal expected, BigDecimal answer, int weight, int earned, String status) {}

    /** 判分结果视图。 */
    record VatSubmitView(BigDecimal score, int earnedWeight, int totalWeight, List<LineView> lines) {}

    /** 缴款结果视图。alreadyPaid=true 命中幂等返回原凭证；noTaxDue=true 应纳税额为 0 无需缴款。 */
    record VatPaymentView(Long voucherId, BigDecimal amount, String filingStatus,
                          boolean alreadyPaid, boolean noTaxDue) {}
}
