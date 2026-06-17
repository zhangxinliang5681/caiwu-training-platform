package com.finlab.tax;

import com.finlab.tax.dto.SurtaxTaskDto;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 纳税申报实训（S7e 附加税费：城建税 + 教育费附加 + 地方教育附加）契约：
 * 建题 + 引擎算标准答案 + 学生申报作答确定性判分 + 计提过账 + 缴款过账（完税闭环）。
 *
 * <p>白盒计税/判分在 {@code com.finlab.tax.domain} 的 {@code SurtaxCalculation}/{@code SurtaxGrading}（同引擎双用）；
 * 计提复用 {@code AccountingService#postVoucher}（借 6403 税金及附加 / 贷 2221 应交税费）；
 * 缴款（借 2221 / 贷 1002 挂 C06）。红线：账套隔离、确定性判分、AI 不计分、过账幂等、金额 BigDecimal。
 */
public interface SurtaxService {

    /** 建一道附加税费申报题（增值税额计税依据 + 三档率），返回任务 id。 */
    Long createSurtaxTask(Long accountSetId, SurtaxTaskDto dto);

    /** 引擎算标准答案（逐环节）——教师复核草稿 / 判分基准。 */
    SurtaxResultView standardAnswer(Long taskId);

    /** 学生提交申报作答（键→数值）做确定性逐环节判分并落库；状态推进至 DECLARED。幂等。 */
    SurtaxSubmitView submit(Long taskId, Map<String, BigDecimal> answer, String idempotencyKey);

    /**
     * 计提过账（借 6403 税金及附加 / 贷 2221 应交税费，金额=附加税费合计）。幂等：已计提返回原凭证。
     * 合计=0 不计提。
     */
    PostingView accrue(Long taskId, String idempotencyKey);

    /**
     * 缴款过账（借 2221 应交税费 / 贷 1002 银行存款，金额=附加税费合计，挂 C06），状态推进至 PAID。
     * 合计=0 不缴款，停 DECLARED 终态。幂等：已缴款返回原凭证。
     */
    PostingView payTax(Long taskId, String idempotencyKey);

    /** 标准答案/计税结果视图。expectedAnswers 逐环节键→值（城建/教育/地方教育/合计）。 */
    record SurtaxResultView(BigDecimal vatPaid, BigDecimal urbanRate, BigDecimal educationRate, BigDecimal localEducationRate,
                            BigDecimal urbanMaintenanceTax, BigDecimal educationSurcharge, BigDecimal localEducationSurcharge,
                            BigDecimal totalSurtax, Map<String, BigDecimal> expectedAnswers) {}

    /** 单环节判分明细。status：CORRECT/WRONG/MISSING。 */
    record LineView(String key, BigDecimal expected, BigDecimal answer, int weight, int earned, String status) {}

    /** 判分结果视图。 */
    record SurtaxSubmitView(BigDecimal score, int earnedWeight, int totalWeight, List<LineView> lines) {}

    /** 过账结果视图（计提/缴款共用）。already=true 命中幂等；nothingToPost=true 合计为 0 无需过账。filingStatus 仅缴款用。 */
    record PostingView(Long voucherId, BigDecimal amount, String filingStatus, boolean already, boolean nothingToPost) {}
}
