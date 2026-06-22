package com.finlab.accounting.core;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.finlab.accounting.api.AccountingService;
import com.finlab.accounting.api.CostAccountingService;
import com.finlab.accounting.api.ReportingService;
import com.finlab.accounting.api.dto.AllocationBasis;
import com.finlab.accounting.api.dto.AuxDeptDto;
import com.finlab.accounting.api.dto.AuxTaskDto;
import com.finlab.accounting.api.dto.CostProductDto;
import com.finlab.accounting.api.dto.CostTaskDto;
import com.finlab.accounting.api.dto.StepDto;
import com.finlab.accounting.api.dto.StepTaskDto;
import com.finlab.accounting.api.dto.WipValuationMethod;
import com.finlab.accounting.api.dto.VoucherDto;
import com.finlab.accounting.api.dto.VoucherEntryDto;
import com.finlab.accounting.core.domain.AuxiliaryAllocation;
import com.finlab.accounting.core.domain.CostAccounting;
import com.finlab.accounting.core.domain.CostAccountingGrading;
import com.finlab.accounting.core.domain.StepCosting;
import com.finlab.accounting.core.infra.*;
import com.finlab.common.BusinessException;
import com.finlab.common.CurrentContext;
import com.finlab.common.Money;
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
 * 成本核算实训（S6a 品种法）实现。
 *
 * <p>白盒计算/判分委托纯 Java {@link CostAccounting}/{@link CostAccountingGrading}（同引擎既算标答又判学生，
 * 零口径漂移）；完工成本结转复用 {@link AccountingService#postVoucher} 走 S1 凭证引擎落账。
 * 红线：账套隔离（tenant 取 {@link CurrentContext}）、判分/结转幂等、金额 {@link Money}/BigDecimal。
 */
@Service
public class CostAccountingServiceImpl implements CostAccountingService {

    private static final String CARRY_DEBIT_ACCOUNT = "1405";  // 库存商品
    private static final String CARRY_CREDIT_ACCOUNT = "5001"; // 生产成本

    private final CostTaskMapper taskMapper;
    private final CostTaskProductMapper productMapper;
    private final CostSubmissionMapper submissionMapper;
    private final CostSubmissionAnswerMapper answerMapper;
    private final AccountingService accountingService;
    private final ReportingService reportingService;
    private final AuxAllocTaskMapper auxTaskMapper;
    private final AuxAllocDeptMapper auxDeptMapper;
    private final AuxAllocConsumptionMapper auxConsMapper;
    private final AuxAllocSubmissionMapper auxSubMapper;
    private final AuxAllocSubmissionAnswerMapper auxAnswerMapper;
    private final StepCostTaskMapper stepTaskMapper;
    private final StepCostStepMapper stepStepMapper;
    private final StepCostSubmissionMapper stepSubMapper;
    private final StepCostSubmissionAnswerMapper stepAnswerMapper;

    public CostAccountingServiceImpl(CostTaskMapper taskMapper, CostTaskProductMapper productMapper,
                                     CostSubmissionMapper submissionMapper, CostSubmissionAnswerMapper answerMapper,
                                     AccountingService accountingService, ReportingService reportingService,
                                     AuxAllocTaskMapper auxTaskMapper, AuxAllocDeptMapper auxDeptMapper,
                                     AuxAllocConsumptionMapper auxConsMapper, AuxAllocSubmissionMapper auxSubMapper,
                                     AuxAllocSubmissionAnswerMapper auxAnswerMapper,
                                     StepCostTaskMapper stepTaskMapper, StepCostStepMapper stepStepMapper,
                                     StepCostSubmissionMapper stepSubMapper, StepCostSubmissionAnswerMapper stepAnswerMapper) {
        this.taskMapper = taskMapper;
        this.productMapper = productMapper;
        this.submissionMapper = submissionMapper;
        this.answerMapper = answerMapper;
        this.accountingService = accountingService;
        this.reportingService = reportingService;
        this.auxTaskMapper = auxTaskMapper;
        this.auxDeptMapper = auxDeptMapper;
        this.auxConsMapper = auxConsMapper;
        this.auxSubMapper = auxSubMapper;
        this.auxAnswerMapper = auxAnswerMapper;
        this.stepTaskMapper = stepTaskMapper;
        this.stepStepMapper = stepStepMapper;
        this.stepSubMapper = stepSubMapper;
        this.stepAnswerMapper = stepAnswerMapper;
    }

    @Override
    @Transactional
    public Long createTask(Long accountSetId, CostTaskDto dto) {
        if (dto.products() == null || dto.products().isEmpty())
            throw new BusinessException("COST_CASE_INVALID", "成本核算题至少需要一个产品");
        AllocationBasis basis = AllocationBasis.of(dto.allocationBasis());
        WipValuationMethod wip = WipValuationMethod.of(dto.wipMethod());
        // 建题即用引擎校验参数合法（不平衡/负值/分配标准合计为零等），不合法快速失败
        try {
            CostAccounting.compute(buildCase(basis, wip, dto.totalOverhead(), dto.products()));
        } catch (IllegalArgumentException ex) {
            throw new BusinessException("COST_CASE_INVALID", ex.getMessage());
        }

        CostTaskPO task = new CostTaskPO();
        task.setTenantId(CurrentContext.tenantId());
        task.setAccountSetId(accountSetId);
        task.setPeriod(dto.period());
        task.setTitle(dto.title());
        task.setMethod(dto.method() == null ? "VARIETY" : dto.method());
        task.setMode(dto.mode() == null ? "PRACTICE" : dto.mode());
        task.setAllocationBasis(basis.name());
        task.setWipMethod(wip.name());
        task.setTotalOverhead(dto.totalOverhead().value());
        task.setStatus("OPEN");
        task.setCreatedAt(LocalDateTime.now());
        taskMapper.insert(task);

        int seq = 0;
        for (CostProductDto p : dto.products()) {
            CostTaskProductPO po = new CostTaskProductPO();
            po.setTenantId(CurrentContext.tenantId());
            po.setTaskId(task.getId());
            po.setSeq(seq++);
            po.setName(p.name());
            po.setCompletedQuantity(p.completedQuantity());
            po.setWipQuantity(p.wipQuantity());
            po.setMaterialCompletionRate(p.materialCompletionRate());
            po.setProcessingCompletionRate(p.processingCompletionRate());
            po.setDirectMaterial(p.directMaterial().value());
            po.setDirectLabor(p.directLabor().value());
            po.setLaborHours(p.laborHours());
            po.setMachineHours(p.machineHours());
            po.setFixedWipCost(p.fixedWipCost() == null ? null : p.fixedWipCost().value());
            po.setPriorWipCost(p.priorWipCost() == null ? null : p.priorWipCost().value());
            po.setCompletedQuotaMaterial(nz(p.completedQuotaMaterial()));
            po.setWipQuotaMaterial(nz(p.wipQuotaMaterial()));
            po.setCompletedQuotaHours(nz(p.completedQuotaHours()));
            po.setWipQuotaHours(nz(p.wipQuotaHours()));
            productMapper.insert(po);
        }
        return task.getId();
    }

    @Override
    public CostResultView standardAnswer(Long taskId) {
        return toCostResultView(CostAccounting.compute(buildCase(requireTask(taskId))));
    }

    @Override
    public CostResultView previewStandardAnswer(CostTaskDto dto) {
        if (dto.products() == null || dto.products().isEmpty())
            throw new BusinessException("COST_CASE_INVALID", "成本核算题至少需要一个产品");
        AllocationBasis basis = AllocationBasis.of(dto.allocationBasis());
        WipValuationMethod wip = WipValuationMethod.of(dto.wipMethod());
        try {
            return toCostResultView(CostAccounting.compute(buildCase(basis, wip, dto.totalOverhead(), dto.products())));
        } catch (IllegalArgumentException ex) {
            throw new BusinessException("COST_CASE_INVALID", ex.getMessage());
        }
    }

    private static CostResultView toCostResultView(CostAccounting.CostResult r) {
        List<ProductView> products = new ArrayList<>();
        for (CostAccounting.ProductCostResult p : r.products())
            products.add(new ProductView(p.name(), p.allocatedOverhead(), p.finishedTotal(), p.wipTotal(), p.unitCost()));
        return new CostResultView(r.overheadRate(), products, r.carryForwardAmount(),
                CostAccountingGrading.expectedAnswers(r));
    }

    @Override
    @Transactional
    public SubmitResultView submit(Long taskId, Map<String, BigDecimal> answer, String idempotencyKey) {
        CostTaskPO task = requireTask(taskId);

        // 幂等：命中已落作答则用其存档答值重新判分（确定性，结果一致），不重复落库
        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            CostSubmissionPO existing = submissionMapper.selectOne(Wrappers.<CostSubmissionPO>lambdaQuery()
                    .eq(CostSubmissionPO::getAccountSetId, task.getAccountSetId())
                    .eq(CostSubmissionPO::getIdempotencyKey, idempotencyKey));
            if (existing != null) return regrade(task, loadAnswers(existing.getId()));
        }

        var std = CostAccountingGrading.defaultStandard(CostAccounting.compute(buildCase(task)));
        var grade = CostAccountingGrading.grade(std, answer);

        CostSubmissionPO sub = new CostSubmissionPO();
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
            CostSubmissionAnswerPO a = new CostSubmissionAnswerPO();
            a.setSubmissionId(sub.getId());
            a.setLineKey(k);
            a.setLineValue(v);
            answerMapper.insert(a);
        });

        return buildSubmitView(std, answer);
    }

    @Override
    @Transactional
    public CarryForwardView carryForward(Long taskId, String idempotencyKey) {
        CostTaskPO task = requireTask(taskId);

        // 幂等：已结转直接返回原凭证，不重复过账（守红线）
        if (task.getCarryVoucherId() != null)
            return new CarryForwardView(task.getCarryVoucherId(), carryAmount(task), true);

        Money amount = carryAmount(task);
        if (amount.isZero())
            throw new BusinessException("COST_NOTHING_TO_CARRY", "无完工产品成本可结转");

        Long voucherId = accountingService.postVoucher(new VoucherDto(
                task.getAccountSetId(), "记", (int) (taskId % 100000),
                YearMonth.parse(task.getPeriod()).atEndOfMonth(), 0, List.of(
                new VoucherEntryDto("完工产品成本结转", CARRY_DEBIT_ACCOUNT, amount, null),
                new VoucherEntryDto("完工产品成本结转", CARRY_CREDIT_ACCOUNT, null, amount))));

        task.setCarryVoucherId(voucherId);
        task.setCarryIdempotencyKey(idempotencyKey);
        task.setStatus("CARRIED");
        taskMapper.updateById(task);
        return new CarryForwardView(voucherId, amount, false);
    }

    @Override
    public BigDecimal latestCostScore(Long accountSetId, String period) {
        List<Long> taskIds = taskMapper.selectList(Wrappers.<CostTaskPO>lambdaQuery()
                        .eq(CostTaskPO::getAccountSetId, accountSetId).eq(CostTaskPO::getPeriod, period))
                .stream().map(CostTaskPO::getId).toList();
        if (taskIds.isEmpty()) return null;
        CostSubmissionPO sub = submissionMapper.selectOne(Wrappers.<CostSubmissionPO>lambdaQuery()
                .in(CostSubmissionPO::getTaskId, taskIds)
                .orderByDesc(CostSubmissionPO::getId).last("limit 1"));
        return sub == null ? null : sub.getScore();
    }

    @Override
    public CostTaskView getCostTask(Long taskId) {
        CostTaskPO task = requireTask(taskId);
        List<CostProductView> products = new ArrayList<>();
        productMapper.selectList(Wrappers.<CostTaskProductPO>lambdaQuery()
                        .eq(CostTaskProductPO::getTaskId, taskId)
                        .orderByAsc(CostTaskProductPO::getSeq).orderByAsc(CostTaskProductPO::getId))
                .forEach(p -> products.add(new CostProductView(p.getName(), p.getCompletedQuantity(), p.getWipQuantity(),
                        p.getMaterialCompletionRate(), p.getProcessingCompletionRate(), p.getDirectMaterial(),
                        p.getDirectLabor(), p.getLaborHours(), p.getMachineHours(), p.getFixedWipCost(), p.getPriorWipCost())));
        return new CostTaskView(task.getPeriod(), task.getTitle(), task.getMethod(), task.getMode(),
                task.getAllocationBasis(), task.getWipMethod(), task.getTotalOverhead(), products);
    }

    // —— S6c 辅助生产费用分配 ——

    @Override
    @Transactional
    public Long createAuxTask(Long accountSetId, AuxTaskDto dto) {
        if (dto.depts() == null || dto.depts().isEmpty())
            throw new BusinessException("AUX_CASE_INVALID", "至少需要一个辅助生产车间");
        AuxiliaryAllocation.Method method = parseAuxMethod(dto.method());
        try {
            AuxiliaryAllocation.allocate(buildAuxInput(dto.depts(), dto.basicConsumers(), dto.consumption()), method);
        } catch (IllegalArgumentException ex) {
            throw new BusinessException("AUX_CASE_INVALID", ex.getMessage());
        }

        AuxAllocTaskPO task = new AuxAllocTaskPO();
        task.setTenantId(CurrentContext.tenantId());
        task.setAccountSetId(accountSetId);
        task.setPeriod(dto.period());
        task.setTitle(dto.title());
        task.setMethod(method.name());
        task.setMode(dto.mode() == null ? "PRACTICE" : dto.mode());
        task.setStatus("OPEN");
        task.setCreatedAt(LocalDateTime.now());
        auxTaskMapper.insert(task);

        int seq = 0;
        for (AuxDeptDto d : dto.depts()) {
            AuxAllocDeptPO po = new AuxAllocDeptPO();
            po.setTenantId(CurrentContext.tenantId());
            po.setTaskId(task.getId());
            po.setSeq(seq++);
            po.setName(d.name());
            po.setDirectCost(d.directCost().value());
            po.setTotalSupply(d.totalSupply());
            po.setPlannedUnitPrice(d.plannedUnitPrice());
            auxDeptMapper.insert(po);
        }
        // 耗用矩阵：basic 受益单位带顺序（结果列稳定），辅助受益方 is_basic=false
        List<String> basics = dto.basicConsumers();
        dto.consumption().forEach((from, row) -> row.forEach((to, qty) -> {
            AuxAllocConsumptionPO po = new AuxAllocConsumptionPO();
            po.setTenantId(CurrentContext.tenantId());
            po.setTaskId(task.getId());
            po.setFromDept(from);
            po.setToConsumer(to);
            boolean isBasic = basics.contains(to);
            po.setIsBasic(isBasic);
            po.setQty(qty);
            po.setSeq(isBasic ? basics.indexOf(to) : 999);
            auxConsMapper.insert(po);
        }));
        return task.getId();
    }

    @Override
    public AuxResultView auxStandardAnswer(Long taskId) {
        AuxAllocTaskPO task = requireAuxTask(taskId);
        AuxiliaryAllocation.Result r = AuxiliaryAllocation.allocate(buildAuxInput(task),
                AuxiliaryAllocation.Method.valueOf(task.getMethod()));
        List<AuxAllocationView> views = new ArrayList<>();
        for (AuxiliaryAllocation.Allocation a : r.allocations())
            views.add(new AuxAllocationView(a.auxName(), a.toBasic(), a.variance()));
        return new AuxResultView(r.method().name(), views, r.totalToBasic(), auxExpected(r));
    }

    @Override
    @Transactional
    public SubmitResultView submitAux(Long taskId, Map<String, BigDecimal> answer, String idempotencyKey) {
        AuxAllocTaskPO task = requireAuxTask(taskId);

        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            AuxAllocSubmissionPO existing = auxSubMapper.selectOne(Wrappers.<AuxAllocSubmissionPO>lambdaQuery()
                    .eq(AuxAllocSubmissionPO::getAccountSetId, task.getAccountSetId())
                    .eq(AuxAllocSubmissionPO::getIdempotencyKey, idempotencyKey));
            if (existing != null) return buildSubmitView(auxStandard(task), loadAuxAnswers(existing.getId()));
        }

        var std = auxStandard(task);
        var grade = CostAccountingGrading.grade(std, answer);

        AuxAllocSubmissionPO sub = new AuxAllocSubmissionPO();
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
        auxSubMapper.insert(sub);

        if (answer != null) answer.forEach((k, v) -> {
            AuxAllocSubmissionAnswerPO a = new AuxAllocSubmissionAnswerPO();
            a.setSubmissionId(sub.getId());
            a.setLineKey(k);
            a.setLineValue(v);
            auxAnswerMapper.insert(a);
        });
        return buildSubmitView(std, answer);
    }

    private List<CostAccountingGrading.StandardLine> auxStandard(AuxAllocTaskPO task) {
        AuxiliaryAllocation.Result r = AuxiliaryAllocation.allocate(buildAuxInput(task),
                AuxiliaryAllocation.Method.valueOf(task.getMethod()));
        List<CostAccountingGrading.StandardLine> lines = new ArrayList<>();
        auxExpected(r).forEach((k, v) -> lines.add(new CostAccountingGrading.StandardLine(k, v, 1)));
        return lines;
    }

    /** 辅助分配标准答案展开为 键→值：ALLOC:辅助:受益（各分配额）+ VARIANCE:辅助（仅计划成本法）。 */
    private static Map<String, BigDecimal> auxExpected(AuxiliaryAllocation.Result r) {
        Map<String, BigDecimal> m = new LinkedHashMap<>();
        for (AuxiliaryAllocation.Allocation a : r.allocations()) {
            a.toBasic().forEach((c, v) -> m.put("ALLOC:" + a.auxName() + ":" + c, v.value()));
            if (r.method() == AuxiliaryAllocation.Method.PLANNED)
                m.put("VARIANCE:" + a.auxName(), a.variance().value());
        }
        return m;
    }

    private Map<String, BigDecimal> loadAuxAnswers(Long submissionId) {
        Map<String, BigDecimal> m = new LinkedHashMap<>();
        auxAnswerMapper.selectList(Wrappers.<AuxAllocSubmissionAnswerPO>lambdaQuery()
                        .eq(AuxAllocSubmissionAnswerPO::getSubmissionId, submissionId))
                .forEach(a -> m.put(a.getLineKey(), a.getLineValue()));
        return m;
    }

    private AuxAllocTaskPO requireAuxTask(Long taskId) {
        AuxAllocTaskPO task = auxTaskMapper.selectById(taskId);
        if (task == null) throw new BusinessException("AUX_TASK_NOT_FOUND", "辅助生产分配题不存在：" + taskId);
        return task;
    }

    private static AuxiliaryAllocation.Method parseAuxMethod(String s) {
        try { return AuxiliaryAllocation.Method.valueOf(s); }
        catch (Exception e) { throw new BusinessException("AUX_CASE_INVALID", "未知分配方法：" + s); }
    }

    private AuxiliaryAllocation.Input buildAuxInput(AuxAllocTaskPO task) {
        List<AuxAllocDeptPO> depts = auxDeptMapper.selectList(Wrappers.<AuxAllocDeptPO>lambdaQuery()
                .eq(AuxAllocDeptPO::getTaskId, task.getId())
                .orderByAsc(AuxAllocDeptPO::getSeq).orderByAsc(AuxAllocDeptPO::getId));
        List<AuxiliaryAllocation.AuxDept> ds = new ArrayList<>();
        for (AuxAllocDeptPO d : depts)
            ds.add(new AuxiliaryAllocation.AuxDept(d.getName(), new Money(d.getDirectCost()),
                    d.getTotalSupply(), d.getPlannedUnitPrice()));

        List<AuxAllocConsumptionPO> cons = auxConsMapper.selectList(Wrappers.<AuxAllocConsumptionPO>lambdaQuery()
                .eq(AuxAllocConsumptionPO::getTaskId, task.getId())
                .orderByAsc(AuxAllocConsumptionPO::getId));
        Map<String, Map<String, BigDecimal>> matrix = new LinkedHashMap<>();
        List<String> basics = new ArrayList<>();
        Map<Integer, String> basicBySeq = new java.util.TreeMap<>();
        for (AuxAllocConsumptionPO c : cons) {
            matrix.computeIfAbsent(c.getFromDept(), k -> new LinkedHashMap<>()).put(c.getToConsumer(), c.getQty());
            if (Boolean.TRUE.equals(c.getIsBasic())) basicBySeq.putIfAbsent(c.getSeq(), c.getToConsumer());
        }
        basics.addAll(basicBySeq.values());
        return new AuxiliaryAllocation.Input(ds, basics, matrix);
    }

    private AuxiliaryAllocation.Input buildAuxInput(List<AuxDeptDto> depts, List<String> basics,
                                                    Map<String, Map<String, BigDecimal>> consumption) {
        List<AuxiliaryAllocation.AuxDept> ds = new ArrayList<>();
        for (AuxDeptDto d : depts)
            ds.add(new AuxiliaryAllocation.AuxDept(d.name(), d.directCost(), d.totalSupply(), d.plannedUnitPrice()));
        return new AuxiliaryAllocation.Input(ds, basics, consumption);
    }

    // —— S6f 分步法（逐步结转法） ——

    @Override
    @Transactional
    public Long createStepTask(Long accountSetId, StepTaskDto dto) {
        if (dto.steps() == null || dto.steps().isEmpty())
            throw new BusinessException("STEP_CASE_INVALID", "分步法至少需要一个生产步骤");
        boolean parallel = isParallelMethod(dto.method());
        // 建题即用对应引擎校验参数合法（负费用/负产量/完工度越界/广义在产品约当负等），不合法快速失败
        try {
            if (parallel) StepCosting.parallelCarryForward(buildParallelSteps(dto.steps()), nz(dto.finishedGoodsQuantity()));
            else StepCosting.sequentialCarryForward(buildSteps(dto.steps()));
        } catch (IllegalArgumentException ex) {
            throw new BusinessException("STEP_CASE_INVALID", ex.getMessage());
        }

        StepCostTaskPO task = new StepCostTaskPO();
        task.setTenantId(CurrentContext.tenantId());
        task.setAccountSetId(accountSetId);
        task.setPeriod(dto.period());
        task.setTitle(dto.title());
        task.setMode(dto.mode() == null ? "PRACTICE" : dto.mode());
        task.setMethod(parallel ? "PARALLEL" : "SEQUENTIAL");
        task.setFinishedGoodsQuantity(parallel ? nz(dto.finishedGoodsQuantity()) : null);
        task.setStatus("OPEN");
        task.setCreatedAt(LocalDateTime.now());
        stepTaskMapper.insert(task);

        int seq = 0;
        for (StepDto s : dto.steps()) {
            StepCostStepPO po = new StepCostStepPO();
            po.setTenantId(CurrentContext.tenantId());
            po.setTaskId(task.getId());
            po.setSeq(seq++);
            po.setName(s.name());
            po.setDirectMaterial(s.directMaterial().value());
            po.setDirectLabor(s.directLabor().value());
            po.setManufacturingOverhead(s.manufacturingOverhead().value());
            po.setCompletedQuantity(s.completedQuantity() == null ? BigDecimal.ZERO : s.completedQuantity());
            po.setWipQuantity(s.wipQuantity() == null ? BigDecimal.ZERO : s.wipQuantity());
            po.setWipCompletionRate(s.wipCompletionRate() == null ? BigDecimal.ONE : s.wipCompletionRate());
            po.setBroadWipMaterialEquiv(nz(s.broadWipMaterialEquiv()));
            po.setBroadWipProcessingEquiv(nz(s.broadWipProcessingEquiv()));
            stepStepMapper.insert(po);
        }
        return task.getId();
    }

    private static boolean isParallelMethod(String method) {
        return "PARALLEL".equalsIgnoreCase(method);
    }

    private static boolean isParallel(StepCostTaskPO task) {
        return "PARALLEL".equalsIgnoreCase(task.getMethod());
    }

    @Override
    public StepResultView stepStandardAnswer(Long taskId) {
        StepCostTaskPO task = requireStepTask(taskId);
        if (isParallel(task))
            throw new BusinessException("STEP_CASE_INVALID", "平行结转法请用平行结转标准答案接口");
        return toStepResultView(StepCosting.sequentialCarryForward(buildStepList(task)));
    }

    @Override
    public StepResultView previewStepStandardAnswer(StepTaskDto dto) {
        if (dto.steps() == null || dto.steps().isEmpty())
            throw new BusinessException("STEP_CASE_INVALID", "分步法至少需要一个生产步骤");
        try {
            return toStepResultView(StepCosting.sequentialCarryForward(buildSteps(dto.steps())));
        } catch (IllegalArgumentException ex) {
            throw new BusinessException("STEP_CASE_INVALID", ex.getMessage());
        }
    }

    private static StepResultView toStepResultView(StepCosting.Result r) {
        List<StepStepView> steps = new ArrayList<>();
        for (StepCosting.StepResult s : r.steps())
            steps.add(new StepStepView(s.name(), s.transferIn(), s.stepCost(), s.totalPool(),
                    s.finishedCost(), s.wipCost(), s.unitTransfer()));
        return new StepResultView(steps, r.finishedGoodsCost(), r.finishedUnitCost(), stepExpected(r));
    }

    @Override
    @Transactional
    public SubmitResultView submitStep(Long taskId, Map<String, BigDecimal> answer, String idempotencyKey) {
        StepCostTaskPO task = requireStepTask(taskId);

        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            StepCostSubmissionPO existing = stepSubMapper.selectOne(Wrappers.<StepCostSubmissionPO>lambdaQuery()
                    .eq(StepCostSubmissionPO::getAccountSetId, task.getAccountSetId())
                    .eq(StepCostSubmissionPO::getIdempotencyKey, idempotencyKey));
            if (existing != null) return buildSubmitView(stepStandard(task), loadStepAnswers(existing.getId()));
        }

        var std = stepStandard(task);
        var grade = CostAccountingGrading.grade(std, answer);

        StepCostSubmissionPO sub = new StepCostSubmissionPO();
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
        stepSubMapper.insert(sub);

        if (answer != null) answer.forEach((k, v) -> {
            StepCostSubmissionAnswerPO a = new StepCostSubmissionAnswerPO();
            a.setSubmissionId(sub.getId());
            a.setLineKey(k);
            a.setLineValue(v);
            stepAnswerMapper.insert(a);
        });
        return buildSubmitView(std, answer);
    }

    private List<CostAccountingGrading.StandardLine> stepStandard(StepCostTaskPO task) {
        Map<String, BigDecimal> expected = isParallel(task)
                ? parallelExpected(StepCosting.parallelCarryForward(buildParallelStepList(task), pfq(task)))
                : stepExpected(StepCosting.sequentialCarryForward(buildStepList(task)));
        List<CostAccountingGrading.StandardLine> lines = new ArrayList<>();
        expected.forEach((k, v) -> lines.add(new CostAccountingGrading.StandardLine(k, v, 1)));
        return lines;
    }

    /** 分步法标准答案展开为 键→值：逐步 TRANSFER/FINISHED/WIP/UNIT + 产成品 FINISHED_GOODS/FINISHED_UNIT。 */
    private static Map<String, BigDecimal> stepExpected(StepCosting.Result r) {
        Map<String, BigDecimal> m = new LinkedHashMap<>();
        for (StepCosting.StepResult s : r.steps()) {
            m.put("TRANSFER:" + s.name(), s.transferIn().value());
            m.put("FINISHED:" + s.name(), s.finishedCost().value());
            m.put("WIP:" + s.name(), s.wipCost().value());
            m.put("UNIT:" + s.name(), s.unitTransfer().value());
        }
        m.put("FINISHED_GOODS", r.finishedGoodsCost().value());
        m.put("FINISHED_UNIT", r.finishedUnitCost().value());
        return m;
    }

    private Map<String, BigDecimal> loadStepAnswers(Long submissionId) {
        Map<String, BigDecimal> m = new LinkedHashMap<>();
        stepAnswerMapper.selectList(Wrappers.<StepCostSubmissionAnswerPO>lambdaQuery()
                        .eq(StepCostSubmissionAnswerPO::getSubmissionId, submissionId))
                .forEach(a -> m.put(a.getLineKey(), a.getLineValue()));
        return m;
    }

    private StepCostTaskPO requireStepTask(Long taskId) {
        StepCostTaskPO task = stepTaskMapper.selectById(taskId);
        if (task == null) throw new BusinessException("STEP_TASK_NOT_FOUND", "分步法成本核算题不存在：" + taskId);
        return task;
    }

    private List<StepCosting.Step> buildStepList(StepCostTaskPO task) {
        List<StepCostStepPO> steps = stepStepMapper.selectList(Wrappers.<StepCostStepPO>lambdaQuery()
                .eq(StepCostStepPO::getTaskId, task.getId())
                .orderByAsc(StepCostStepPO::getSeq).orderByAsc(StepCostStepPO::getId));
        List<StepCosting.Step> domain = new ArrayList<>();
        for (StepCostStepPO p : steps)
            domain.add(new StepCosting.Step(p.getName(), new Money(p.getDirectMaterial()),
                    new Money(p.getDirectLabor()), new Money(p.getManufacturingOverhead()),
                    p.getCompletedQuantity(), p.getWipQuantity(), p.getWipCompletionRate()));
        return domain;
    }

    private List<StepCosting.Step> buildSteps(List<StepDto> steps) {
        List<StepCosting.Step> domain = new ArrayList<>();
        for (StepDto s : steps)
            domain.add(new StepCosting.Step(s.name(), s.directMaterial(), s.directLabor(), s.manufacturingOverhead(),
                    s.completedQuantity(), s.wipQuantity() == null ? BigDecimal.ZERO : s.wipQuantity(),
                    s.wipCompletionRate() == null ? BigDecimal.ONE : s.wipCompletionRate()));
        return domain;
    }

    // —— S6h 平行结转分步法 ——

    @Override
    public ParallelResultView parallelStepStandardAnswer(Long taskId) {
        StepCostTaskPO task = requireStepTask(taskId);
        if (!isParallel(task))
            throw new BusinessException("STEP_CASE_INVALID", "逐步结转法请用逐步结转标准答案接口");
        return toParallelResultView(StepCosting.parallelCarryForward(buildParallelStepList(task), pfq(task)));
    }

    @Override
    public ParallelResultView previewParallelStepStandardAnswer(StepTaskDto dto) {
        if (dto.steps() == null || dto.steps().isEmpty())
            throw new BusinessException("STEP_CASE_INVALID", "平行结转法至少需要一个生产步骤");
        try {
            return toParallelResultView(StepCosting.parallelCarryForward(
                    buildParallelSteps(dto.steps()), nz(dto.finishedGoodsQuantity())));
        } catch (IllegalArgumentException ex) {
            throw new BusinessException("STEP_CASE_INVALID", ex.getMessage());
        }
    }

    /** 平行结转法产成品产量（任务级，空回退 0）。 */
    private static BigDecimal pfq(StepCostTaskPO task) {
        return nz(task.getFinishedGoodsQuantity());
    }

    private static ParallelResultView toParallelResultView(StepCosting.ParallelResult r) {
        List<ParallelStepView> steps = new ArrayList<>();
        for (StepCosting.ParallelStepResult s : r.steps())
            steps.add(new ParallelStepView(s.name(), s.toFinishedMaterial(), s.toFinishedProcessing(),
                    s.toFinishedShare(), s.broadWipCost()));
        return new ParallelResultView(steps, r.finishedGoodsCost(), r.finishedUnitCost(), parallelExpected(r));
    }

    /** 平行结转法标准答案展开为 键→值：逐步 STEP_FINISHED/STEP_WIP + 产成品 FINISHED_GOODS/FINISHED_UNIT。 */
    private static Map<String, BigDecimal> parallelExpected(StepCosting.ParallelResult r) {
        Map<String, BigDecimal> m = new LinkedHashMap<>();
        for (StepCosting.ParallelStepResult s : r.steps()) {
            m.put("STEP_FINISHED:" + s.name(), s.toFinishedShare().value());
            m.put("STEP_WIP:" + s.name(), s.broadWipCost().value());
        }
        m.put("FINISHED_GOODS", r.finishedGoodsCost().value());
        m.put("FINISHED_UNIT", r.finishedUnitCost().value());
        return m;
    }

    private List<StepCosting.ParallelStep> buildParallelStepList(StepCostTaskPO task) {
        List<StepCostStepPO> steps = stepStepMapper.selectList(Wrappers.<StepCostStepPO>lambdaQuery()
                .eq(StepCostStepPO::getTaskId, task.getId())
                .orderByAsc(StepCostStepPO::getSeq).orderByAsc(StepCostStepPO::getId));
        List<StepCosting.ParallelStep> domain = new ArrayList<>();
        for (StepCostStepPO p : steps)
            domain.add(new StepCosting.ParallelStep(p.getName(), new Money(p.getDirectMaterial()),
                    new Money(p.getDirectLabor()), new Money(p.getManufacturingOverhead()),
                    nz(p.getBroadWipMaterialEquiv()), nz(p.getBroadWipProcessingEquiv())));
        return domain;
    }

    private List<StepCosting.ParallelStep> buildParallelSteps(List<StepDto> steps) {
        List<StepCosting.ParallelStep> domain = new ArrayList<>();
        for (StepDto s : steps)
            domain.add(new StepCosting.ParallelStep(s.name(), s.directMaterial(), s.directLabor(),
                    s.manufacturingOverhead(), nz(s.broadWipMaterialEquiv()), nz(s.broadWipProcessingEquiv())));
        return domain;
    }

    // —— S6g 账上取数轨（从账簿自动归集） ——

    @Override
    public LedgerCollectView collectFromLedger(Long accountSetId, String period,
                                               String overheadAccount, String productionAccount) {
        String oh = (overheadAccount == null || overheadAccount.isBlank()) ? "5101" : overheadAccount.trim();
        String prod = (productionAccount == null || productionAccount.isBlank()) ? "5001" : productionAccount.trim();
        ReportingService.TrialBalanceView tb = reportingService.trialBalance(accountSetId, period);
        return new LedgerCollectView(period, oh, debitIncurredByPrefix(tb, oh), prod, debitIncurredByPrefix(tb, prod));
    }

    /** 按科目代码前缀汇总本期借方发生额（兼容末级与明细账户，如 5101/510101…）。 */
    private static Money debitIncurredByPrefix(ReportingService.TrialBalanceView tb, String prefix) {
        Money sum = Money.ZERO;
        for (ReportingService.TrialBalanceRow r : tb.rows())
            if (r.accountCode() != null && r.accountCode().startsWith(prefix) && r.debitIncurred() != null)
                sum = sum.add(r.debitIncurred());
        return sum;
    }

    // ---- 内部 ----

    private Money carryAmount(CostTaskPO task) {
        return CostAccounting.compute(buildCase(task)).carryForwardAmount();
    }

    /** 用存档答值重新判分（幂等返回路径）。 */
    private SubmitResultView regrade(CostTaskPO task, Map<String, BigDecimal> answer) {
        var std = CostAccountingGrading.defaultStandard(CostAccounting.compute(buildCase(task)));
        return buildSubmitView(std, answer);
    }

    private SubmitResultView buildSubmitView(List<CostAccountingGrading.StandardLine> std, Map<String, BigDecimal> answer) {
        var grade = CostAccountingGrading.grade(std, answer);
        Map<String, CostAccountingGrading.LineResult> byKey = new LinkedHashMap<>();
        grade.lines().forEach(l -> byKey.put(l.key(), l));
        List<LineView> lines = new ArrayList<>();
        for (CostAccountingGrading.StandardLine sl : std) {
            var lr = byKey.get(sl.key());
            BigDecimal ans = answer == null ? null : answer.get(sl.key());
            lines.add(new LineView(sl.key(), sl.expected(), ans, sl.weight(), lr.earned(), lr.status()));
        }
        return new SubmitResultView(grade.score(), grade.earnedWeight(), grade.totalWeight(), lines);
    }

    private Map<String, BigDecimal> loadAnswers(Long submissionId) {
        Map<String, BigDecimal> m = new LinkedHashMap<>();
        answerMapper.selectList(Wrappers.<CostSubmissionAnswerPO>lambdaQuery()
                        .eq(CostSubmissionAnswerPO::getSubmissionId, submissionId))
                .forEach(a -> m.put(a.getLineKey(), a.getLineValue()));
        return m;
    }

    private CostTaskPO requireTask(Long taskId) {
        CostTaskPO task = taskMapper.selectById(taskId);
        if (task == null) throw new BusinessException("COST_TASK_NOT_FOUND", "成本核算题不存在：" + taskId);
        return task;
    }

    /** null 安全：缺省取 0（定额/广义在产品约当列在非对应方法下不参与计算）。 */
    private static BigDecimal nz(BigDecimal v) { return v == null ? BigDecimal.ZERO : v; }

    private CostAccounting.CostCase buildCase(CostTaskPO task) {
        AllocationBasis basis = AllocationBasis.of(task.getAllocationBasis());
        WipValuationMethod wip = WipValuationMethod.of(task.getWipMethod());
        List<CostTaskProductPO> products = productMapper.selectList(Wrappers.<CostTaskProductPO>lambdaQuery()
                .eq(CostTaskProductPO::getTaskId, task.getId())
                .orderByAsc(CostTaskProductPO::getSeq)
                .orderByAsc(CostTaskProductPO::getId));
        List<CostAccounting.CostProduct> domain = new ArrayList<>();
        for (CostTaskProductPO p : products) {
            BigDecimal base = basis.baseOf(p.getLaborHours(), p.getMachineHours(),
                    p.getCompletedQuantity(), p.getWipQuantity(), p.getDirectLabor(), p.getDirectMaterial());
            domain.add(new CostAccounting.CostProduct(p.getName(),
                    p.getCompletedQuantity(), p.getWipQuantity(),
                    p.getMaterialCompletionRate(), p.getProcessingCompletionRate(),
                    new Money(p.getDirectMaterial()), new Money(p.getDirectLabor()), base,
                    new Money(p.getFixedWipCost() == null ? BigDecimal.ZERO : p.getFixedWipCost()),
                    new Money(p.getPriorWipCost() == null ? BigDecimal.ZERO : p.getPriorWipCost()),
                    nz(p.getCompletedQuotaMaterial()), nz(p.getWipQuotaMaterial()),
                    nz(p.getCompletedQuotaHours()), nz(p.getWipQuotaHours())));
        }
        return new CostAccounting.CostCase(domain, new Money(task.getTotalOverhead()), wip);
    }

    private CostAccounting.CostCase buildCase(AllocationBasis basis, WipValuationMethod wip,
                                              Money totalOverhead, List<CostProductDto> products) {
        List<CostAccounting.CostProduct> domain = new ArrayList<>();
        for (CostProductDto p : products) {
            BigDecimal base = basis.baseOf(p.laborHours(), p.machineHours(),
                    p.completedQuantity(), p.wipQuantity(),
                    p.directLabor() == null ? null : p.directLabor().value(),
                    p.directMaterial() == null ? null : p.directMaterial().value());
            domain.add(new CostAccounting.CostProduct(p.name(),
                    p.completedQuantity(), p.wipQuantity(),
                    p.materialCompletionRate(), p.processingCompletionRate(),
                    p.directMaterial(), p.directLabor(), base,
                    p.fixedWipCost() == null ? Money.ZERO : p.fixedWipCost(),
                    p.priorWipCost() == null ? Money.ZERO : p.priorWipCost(),
                    nz(p.completedQuotaMaterial()), nz(p.wipQuotaMaterial()),
                    nz(p.completedQuotaHours()), nz(p.wipQuotaHours())));
        }
        return new CostAccounting.CostCase(domain, totalOverhead, wip);
    }
}
