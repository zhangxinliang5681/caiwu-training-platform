package com.finlab.analysis;

import com.finlab.analysis.dto.FinancialAnalysisTaskDto;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 财务分析实训（S8a）契约：建题（给定报表数据）+ 引擎算标准比率 + 学生填比率确定性逐环节判分。
 *
 * <p>白盒算比率/判分在 {@code com.finlab.analysis.domain} 的 {@code FinancialRatio}/{@code FinancialAnalysisGrading}
 * （同引擎双用，零口径漂移）。红线：账套隔离、判分确定性、AI 不计分、提交幂等、金额 BigDecimal。
 * 财务分析无过账/缴款步骤（区别于 S7 纳税）。S8a 手工录入轨（账上取数留 S8a-2）。
 */
public interface FinancialAnalysisService {

    /** 建一道财务分析题（给定报表数据），返回任务 id。 */
    Long createAnalysisTask(Long accountSetId, FinancialAnalysisTaskDto dto);

    /** 引擎算标准答案（逐比率）——教师复核草稿 / 判分基准 / 练习态精讲。 */
    AnalysisResultView standardAnswer(Long taskId);

    /** 学生提交比率作答（键→数值）做确定性逐环节判分并落库。幂等。 */
    AnalysisSubmitView submit(Long taskId, Map<String, BigDecimal> answer, String idempotencyKey);

    /**
     * S8a-2 账上取数（双轨第二轨）：从本账套报表（科目余额表/三表）自动归集报表项预填，供建题前一键带出（仍可手工校对覆盖）。
     * 只读账、不改账。发展能力对比项需多期，不在账上取数范围（留手工填）。
     */
    PrefillView prefillFromBooks(Long accountSetId, String period);

    /**
     * S8b-2 综合实训联动：读本账套+期间最新一次财务分析判分得分（只读），供综合成绩按环节合成。
     * 该账套该期间未提交则返回 {@code null}（综合分按已完成环节权重归一）。
     */
    BigDecimal latestAnalysisScore(Long accountSetId, String period);

    /** 账上取数归集出的报表项（10 项），供前端预填建题表单。 */
    record PrefillView(BigDecimal currentAssets, BigDecimal inventory, BigDecimal accountsReceivable,
                       BigDecimal totalAssets, BigDecimal currentLiabilities, BigDecimal totalLiabilities,
                       BigDecimal ownerEquity, BigDecimal revenue, BigDecimal operatingCost, BigDecimal netProfit) {}

    /** 单个比率视图：键 + 标准值（2 位）+ 单位（MULTIPLE 倍 / PERCENT % / TIMES 次）。 */
    record RatioView(String key, BigDecimal value, String unit) {}

    /** 标准答案/分析结果视图。ratios 有序（含单位）；expectedAnswers 逐比率键→值（判分基准）。 */
    record AnalysisResultView(List<RatioView> ratios, Map<String, BigDecimal> expectedAnswers) {}

    /** 单环节判分明细。status：CORRECT/WRONG/MISSING。 */
    record LineView(String key, BigDecimal expected, BigDecimal answer, int weight, int earned, String status) {}

    /** 判分结果视图。 */
    record AnalysisSubmitView(BigDecimal score, int earnedWeight, int totalWeight, List<LineView> lines) {}
}
