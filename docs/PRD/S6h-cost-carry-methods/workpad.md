# S6h 成本结转两法 · workpad（中断续跑）

> 立项 2026-06-18（承留白排期 P1）。用户「直接动工」跳过完整 grill-me，设计假设见下，按 12 步推进。

## 范围
- **定额比例法**（完工/在产品划分新方法，挂 `WipValuationMethod`）：材料按定额材料、人工+制造费用按定额工时分配。
- **平行结转分步法**（分步法新方法，挂 `StepCosting`）：各步不结转半成品，平行汇总本步计入产成品份额。

## 设计假设（grill-me 略，按教学标准口径定）
- **定额比例法**：完工分得 = 项目费用 × 完工定额 ÷ (完工定额+在产品定额)，在产品=余额（倒挤守恒）；定额合计为 0 全归完工。新增产品级输入：完工/在产品的定额材料、定额工时。
- **平行结转法**：本步份额 = 本步费用 × 产成品产量 ÷ (产成品产量 + 本步广义在产品约当)；两层约当（材料层一次投入按数量、加工层按完工度折算）；广义在产品=本步未完工+已转后步未最终完工。产成品产量全步共用。
- **判分**：定额比例法走现有 `CostAccountingGrading`（CostResult 自动流过，零改）；平行结转法结果形态不同（ParallelResult），判分映射待定（见步骤 7 剩余）。

## 进度（12 步）
- [x] **步 7 域核心（白盒 TDD）**：
  - `WipValuationMethod` +`QUOTA_PROPORTION`（accounting-api）。
  - `CostAccounting.CostProduct` +4 定额字段（向后兼容构造保旧调用）+`quota(...)`工厂；`splitProduct` +QUOTA_PROPORTION 案例 +`splitQuota` +校验。
  - `StepCosting` +`parallelCarryForward`/`ParallelStep`/`ParallelStepResult`/`ParallelResult` +`shareToFinished` +校验。
  - 单测：CostAccountingTest +3（定额比例法 主算例守恒/零定额/负定额）；StepCostingTest +3（平行汇总守恒/无在产/校验）。
  - **验证**：`mvn -o -pl finlab-accounting-core -am test` 全 47 单测绿，无回归。
- [x] **步 5 OpenAPI(契约)**（TASK-063）：`CostProductDto` +4 定额字段(+11 参兼容构造)；`StepDto` +2 广义在产品约当(+7 参兼容)；`StepTaskDto` +method+finishedGoodsQuantity(+4 参兼容)；`CostAccountingService` 加 `ParallelStepView`/`ParallelResultView`+`parallelStepStandardAnswer`/`previewParallelStepStandardAnswer`。
- [x] **步 6 DB**（TASK-063）：Flyway **V33**(`V33__cost_carry_methods.sql`)——cost_task_product +4 定额列；step_cost_task +method+finished_goods_quantity；step_cost_step +2 约当列。全 ALTER 加列、向后兼容。
- [x] **步 7 剩余 服务层**（TASK-063）：`CostAccountingServiceImpl` createTask/buildCase(PO/DTO) 串定额(QUOTA_PROPORTION 复用 compute/判分)；createStepTask/stepStandard/submitStep 按 method 分支；`parallelExpected`(STEP_FINISHED:步/STEP_WIP:步+FINISHED_GOODS/FINISHED_UNIT) 隔离连环错；`StepCostingController` +parallel-standard-answer。定额比例法走品种法既有 carry-forward 过账；平行结转法判分不过账(同逐步法)。
- [x] **步 8/9 前端**（TASK-063）：`cost.ts` 加字段类型/ParallelResultView/parallelStandardAnswer/parallelLineLabel；`StepWorkspace` 结转法下拉(逐步/平行)+平行输入/精讲；`CostWorkspace` wip 下拉加定额比例法+定额输入区。裸 fetch 跳 SDK 生成。
- [ ] **步 10 E2E**：Playwright 覆盖两法（隔离实例范式）——**待隔离实跑**(共享 8888 早于 V33/新端点；后端 CostAccountingIT 真库 8/8 已覆盖两法全链路)。
- [x] **步 7 验证 + 步 12 Act**（TASK-063）：`CostAccountingIT` 真库 8/8(含两法锚定数)；全反应堆 mvn test + ArchUnit 11/11 绿；前端 build 绿；记忆/CLAUDE.md/workpad 回写。

## 状态
**S6h 全栈闭环就位**（TASK-063）。仅剩步 10 Playwright E2E 待隔离实例实跑（守"重启需协调"）。
