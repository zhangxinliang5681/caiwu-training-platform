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
- [ ] **步 5 OpenAPI**：CostTaskDto/Product DTO 加定额字段；平行结转法入参（步骤+广义在产品约当+产成品产量）契约。
- [ ] **步 6 DB**：Flyway **V33**——cost_product 加定额列（完工/在产品 定额材料、定额工时）；平行结转步骤存储（新表或复用 step 表加列）。
- [ ] **步 7 剩余 服务层**：`CostAccountingServiceImpl` 接 method=QUOTA_PROPORTION 透传定额字段；平行结转法建题/算标答/判分编排（含 ParallelResult→判分键映射，承隔离连环错范式）；结转走凭证引擎。
- [ ] **步 8 类型同步**：openapi → api-client（裸 fetch 范式可跳生成）。
- [ ] **步 4/9 前端**：CostWorkspace 方法下拉加两法 + 定额/平行结转输入区。
- [ ] **步 10 E2E**：Playwright `*-closure` 覆盖两法（隔离实例范式）。
- [ ] **步 11/12 复核 + Act**：§7 十问 + 记忆回写。

## 下一步
从「步 5/6」起：先定 DTO + Flyway V33 的字段，再接服务层。平行结转法判分映射需设计 ParallelResult 的判分键（建议 STEP_FINISHED:步名 / FG_COST / FG_UNIT）。
