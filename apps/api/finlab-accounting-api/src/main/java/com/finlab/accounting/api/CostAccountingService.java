package com.finlab.accounting.api;

import com.finlab.accounting.api.dto.AuxTaskDto;
import com.finlab.accounting.api.dto.CostTaskDto;
import com.finlab.accounting.api.dto.StepTaskDto;
import com.finlab.common.Money;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 成本核算实训（S6a 品种法）契约：建题 + 引擎算标准答案 + 学生作答确定性判分 + 完工成本结转过账。
 *
 * <p>白盒计算与判分在 accounting-core 的 {@code CostAccounting}/{@code CostAccountingGrading}；
 * 结转过账复用 {@link AccountingService#postVoucher}。涉钱/分配/结转判分确定性、AI 不计分（红线）。
 */
public interface CostAccountingService {

    /** 建一道成本核算题（业务参数 + 方法 + 模式），返回任务 id。 */
    Long createTask(Long accountSetId, CostTaskDto dto);

    /** 引擎算标准答案（逐环节）——既是教师复核草稿，也是判分基准。 */
    CostResultView standardAnswer(Long taskId);

    /**
     * 学生提交作答（键→数值，键义见判分引擎）做确定性逐环节判分并落库。
     * 幂等：同账套同 idempotencyKey 重试直接返回首次结果，不重复落库。
     */
    SubmitResultView submit(Long taskId, Map<String, BigDecimal> answer, String idempotencyKey);

    /**
     * 完工产品成本结转过账（借 库存商品1405 / 贷 生产成本5001，金额=完工成本合计）。
     * 幂等：已结转返回原凭证、不重复过账（守"已记账凭证不可直改、重算前幂等"红线）。
     */
    CarryForwardView carryForward(Long taskId, String idempotencyKey);

    // —— S6c 辅助生产费用分配 ——

    /** 建一道辅助生产费用分配题（车间 + 基本受益单位 + 耗用矩阵 + 方法），返回任务 id。 */
    Long createAuxTask(Long accountSetId, AuxTaskDto dto);

    /** 引擎算辅助生产分配标准答案（各辅助→各基本受益单位金额 + 差异 + 逐项标准值）。 */
    AuxResultView auxStandardAnswer(Long taskId);

    /** 学生提交辅助生产分配作答做确定性判分（键义：ALLOC:辅助:受益、VARIANCE:辅助）。幂等同 submit。 */
    SubmitResultView submitAux(Long taskId, Map<String, BigDecimal> answer, String idempotencyKey);

    // —— S6f 分步法（逐步结转法） ——

    /** 建一道分步法成本核算题（多步骤顺序结转），返回任务 id。 */
    Long createStepTask(Long accountSetId, StepTaskDto dto);

    /** 引擎算分步法标准答案（逐步：转入/本步费用/成本池/完工/在产/单位结转 + 产成品总成本/单位成本）。 */
    StepResultView stepStandardAnswer(Long taskId);

    /**
     * 学生提交分步法作答做确定性判分。判分键随结转法而定：
     * 逐步结转 TRANSFER:步/FINISHED:步/WIP:步/UNIT:步 + FINISHED_GOODS/FINISHED_UNIT；
     * 平行结转 STEP_FINISHED:步/STEP_WIP:步 + FINISHED_GOODS/FINISHED_UNIT。幂等同 submit。
     */
    SubmitResultView submitStep(Long taskId, Map<String, BigDecimal> answer, String idempotencyKey);

    // —— S6h 平行结转分步法 ——

    /**
     * 引擎算平行结转分步法标准答案（各步计入产成品份额：材料层/加工层/合计 + 留存广义在产品；
     * 平行汇总产成品总成本/单位成本 + 逐环节标准值）。仅用于 method=PARALLEL 的任务。
     */
    ParallelResultView parallelStepStandardAnswer(Long taskId);

    /** 教师出题预览（平行结转分步法）：直接按步骤参数算各步份额与产成品成本，不建账不落库。 */
    ParallelResultView previewParallelStepStandardAnswer(StepTaskDto dto);

    // —— 教师出题：标准答案预览（引擎算，不建账、不落库） ——

    /** 教师出题预览（品种/分批法）：直接按题目参数算标准答案，不建账不落库，供教师出题即时校验与复核。 */
    CostResultView previewStandardAnswer(CostTaskDto dto);

    /** 教师出题预览（分步法）：直接按步骤参数算逐步结转标准答案，不建账不落库。 */
    StepResultView previewStepStandardAnswer(StepTaskDto dto);

    // —— S6g 账上取数轨（数据源双轨之"从账簿自动归集"） ——

    /**
     * 从已记账账簿读取制造费用(默认 5101)与生产成本(默认 5001)的借方发生额(本期归集额)，供建题/作答取数。
     * 与"手工录入"并列为数据源双轨；只读不改账，按科目代码前缀汇总（含明细账户）。
     */
    LedgerCollectView collectFromLedger(Long accountSetId, String period, String overheadAccount, String productionAccount);

    /** S11 教学组织：读本账套+期间最新一次成本核算判分得分（只读，不改账），供域作业成绩册并轨。未做返回 {@code null}。 */
    BigDecimal latestCostScore(Long accountSetId, String period);

    /** S11 教学组织：读成本核算任务底稿（题目参数+产品集，不含答案），供被指派学生在工作区作答。 */
    CostTaskView getCostTask(Long taskId);

    /** 成本任务底稿视图（业务资料，不含答案；金额用 BigDecimal 直出数值）。 */
    record CostTaskView(String period, String title, String method, String mode,
                        String allocationBasis, String wipMethod, BigDecimal totalOverhead,
                        List<CostProductView> products) {}
    record CostProductView(String name, BigDecimal completedQuantity, BigDecimal wipQuantity,
                           BigDecimal materialCompletionRate, BigDecimal processingCompletionRate,
                           BigDecimal directMaterial, BigDecimal directLabor, BigDecimal laborHours,
                           BigDecimal machineHours, BigDecimal fixedWipCost, BigDecimal priorWipCost) {}

    /** 账上取数结果：制造费用/生产成本科目本期借方发生额（归集额）。 */
    record LedgerCollectView(String period, String overheadAccount, Money overheadCollected,
                             String productionAccount, Money productionCollected) {}

    /** 单步结转结果：转入半成品 + 本步费用 = 成本池，按约当分层划分完工/在产，完工转下一步。 */
    record StepStepView(String name, Money transferIn, Money stepCost, Money totalPool,
                        Money finishedCost, Money wipCost, Money unitTransfer) {}

    /** 分步法标准答案视图：各步明细 + 产成品总成本/单位成本 + 逐环节标准值。 */
    record StepResultView(List<StepStepView> steps, Money finishedGoodsCost, Money finishedUnitCost,
                          Map<String, BigDecimal> expectedAnswers) {}

    /** 平行结转法单步份额：本步费用计入产成品的材料层/加工层/合计份额 + 留存广义在产品成本。 */
    record ParallelStepView(String name, Money toFinishedMaterial, Money toFinishedProcessing,
                            Money toFinishedShare, Money broadWipCost) {}

    /** 平行结转法标准答案视图：各步份额明细 + 平行汇总产成品总成本/单位成本 + 逐环节标准值。 */
    record ParallelResultView(List<ParallelStepView> steps, Money finishedGoodsCost, Money finishedUnitCost,
                              Map<String, BigDecimal> expectedAnswers) {}

    /** 单辅助车间分配结果：分给各基本受益单位金额 + 差异（仅计划成本法非零）。 */
    record AuxAllocationView(String auxName, Map<String, Money> toBasic, Money variance) {}

    /** 辅助生产分配标准答案视图。 */
    record AuxResultView(String method, List<AuxAllocationView> allocations,
                         Money totalToBasic, Map<String, BigDecimal> expectedAnswers) {}

    /** 单产品成本计算单一行。 */
    record ProductView(String name, Money allocatedOverhead, Money finishedTotal, Money wipTotal, Money unitCost) {}

    /** 标准答案视图：分配率 + 各产品成本计算单 + 结转合计 + 逐环节标准值（键→值）。 */
    record CostResultView(BigDecimal overheadRate, List<ProductView> products,
                          Money carryForwardAmount, Map<String, BigDecimal> expectedAnswers) {}

    /** 单环节判分明细。status：CORRECT/WRONG/MISSING。 */
    record LineView(String key, BigDecimal expected, BigDecimal answer, int weight, int earned, String status) {}

    /** 判分结果视图。 */
    record SubmitResultView(BigDecimal score, int earnedWeight, int totalWeight, List<LineView> lines) {}

    /** 结转结果视图。alreadyCarried=true 表示命中幂等、返回原凭证。 */
    record CarryForwardView(Long voucherId, Money amount, boolean alreadyCarried) {}
}
