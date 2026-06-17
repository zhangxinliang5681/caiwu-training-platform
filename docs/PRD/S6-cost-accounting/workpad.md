# S6 · 成本核算实训 — workpad（中断续跑凭据）

切片：S6-cost-accounting ｜ 阶段三 ｜ 开始：2026-06-16
范围（CLAUDE.md §12）：费用归集分配 + 生产成本结转 + 产品成本计算。主白盒点：核算引擎。

> 与「日志落实(审计)」「S10 助教」两会话并行。**本切片走全新算法 + 可能新增 V14 迁移，零碰其文件**。
> 改共享文件（父 pom / SecurityConfig / openapi / SDK / ArchitectureTest / 记忆）前先 `git status` + Read。
> 迁移号：V13=audit 已占（见 audit-log workpad），本切片如需建表用 **V14**（开工前 `ls db/migration` 确认）。

## 12 步进度（S6a 品种法最简闭环）
- [x] 1. grill-me 审讯 → **spec.md 定稿**（2026-06-16，6 主问 + 1 批 4 问全拍板，见 spec §二；S6 拆 S6a-g，先做 S6a）
- [⏭] 2/3. HTML demo + 签字（用户 2026-06-17 拍板：**不做 demo，全部真实**，跳过）
- [x] 4. Vue 原型 ✅（2026-06-17）：`CostWorkspace.vue`(复用 S3/S5 仿真壳,四步)+`api/cost.ts`(裸 fetch)+路由 `/student/cost`+StudentHome 入口；vue-tsc+vite build 绿
- [⏭] 5/8. OpenAPI/SDK（前端用**裸 fetch**同 S10 范式，未改生成 SDK，避并发 churn）
- [x] 6. 数据库建模 ✅ **V15**__cost_accounting.sql（原占 V14 与 S10c assistant_config 撞号→礼让 V15；4 表）
- [x] 7(白盒核心). **成本核算引擎 + 确定性判分 ✅ 绿**（2026-06-16）：见下「7 核心落地记录」
- [x] 7(持久化). **CostAccountingService 契约+impl + IT ✅ 绿**（2026-06-16，真 MySQL 3/3）：见下「7 持久化落地记录」
- [x] 7(web). **CostAccountingController REST ✅**（2026-06-17，/api/account-sets/{setId}/cost-tasks/**，未改 SecurityConfig）
- [x] 9/10. **联调 + E2E ✅ 绿**（2026-06-17 重启系统后）：见下「9/10 落地记录」
- [ ] 11. 系统设计 + 客户对齐复核（10 问）— S6a 主体完成，复核待整理
- [ ] 12. Act 合并（TASK-025 / ADR-012 / 术语 §3.5 / project-memory 已回写；待最终入库）

## 7 核心落地记录（白盒引擎 + 判分，2026-06-16）
- 沿用 S5 范式**并入 accounting-core/domain**（同核算引擎白盒 + 避让并发 S10/审计的共享文件）。纯 Java，零 Spring/DB。
- **`CostAccounting`**（品种法引擎）：制造费用按工时分配(末位倒挤尾差→Σ分配额恒等待分配额) → 生产费用按成本项目合计 → **约当产量法**完工/在产品划分(材料用材料完工度、人工/制费用加工完工度；在产品成本=项目合计−完工成本保证守恒；完工度/在产品=0 退化"不计在产品") → 产品成本计算单(总成本/单位成本) → 完工成本结转合计。金额全 `Money`(BigDecimal HALF_UP)，域内用 `.value()` 算再包回，**未碰 common/Money 共享文件**。
- **`CostAccountingGrading`**（确定性判分）：`expectedAnswers(CostResult)`→键(OVERHEAD_RATE/OVERHEAD:名/FINISHED:名/WIP:名/UNIT:名/CARRY)→标准值；`grade` 逐环节加权比对，`compareTo` 忽略 scale。**隔离连环错**：每环节标准值由引擎从标准上游算出，学生逐项独立比对，上一步错不连坐下一步（测试已证：分配率错→仅丢 1 项=90 分，下游照常得分）。AI 不计分（红线）。
- **测试**：`CostAccountingTest` 4（算例守恒/尾差倒挤/总工时为零拒绝/负金额拒绝）+ `CostAccountingGradingTest` 4（全对100/隔离连环错90/缺项MISSING/忽略小数位）。
- 验证：`mvn -f apps/api/pom.xml -pl finlab-accounting-core -am test -Dtest='CostAccountingTest,CostAccountingGradingTest'`→8/8 绿；**accounting-core 域单测 20/20 零回归**。
- 锚定算例（写在测试注释）：甲乙两产品，制造费用 40000/工时 6000+4000→率 4；甲含在产品(约当产量法)完工 73600/在产 28400/单位 92；乙不计在产品 58000/单位 100；结转合计 131600。

## 7 持久化落地记录（契约+impl+IT，2026-06-16）
- **契约** `accounting-api/CostAccountingService`（createTask/standardAnswer/submit/carryForward + 视图 record）+ DTO `CostTaskDto`/`CostProductDto`。外围只见接口，不碰 core。
- **建模** `V15__cost_accounting.sql` 4 表：cost_task(+结转幂等列 carry_voucher_id/carry_idempotency_key) / cost_task_product / cost_submission(账套×幂等键唯一) / cost_submission_answer。红线齐（tenant+account_set+审计+version+软删+幂等）。
- **⚠️ 并发撞号**：原占 V14 与 S10c 会话的 `V14__assistant_config.sql` 撞号（Flyway "more than one migration v14"），**礼让顺延 V15**。教训：建表前 `ls db/migration` 仅在写时确认仍不够，需 IT 阶段再核（并发会话同分钟内会抢号）。
- **impl** `accounting-core/CostAccountingServiceImpl`：DTO→域引擎 `CostAccounting.compute` 算标答；`CostAccountingGrading` 判分；结转走 `AccountingService.postVoucher`（借1405/贷5001 完工成本合计，**非现金科目，不触发并发会话新加的 VOUCHER_CASHFLOW_UNTAGGED 规则**）。submit/carryForward 幂等（账套×key）。4 PO + 4 Mapper（@Mapper bootstrap 自动扫）。
- **IT** `finlab-bootstrap/CostAccountingIT` **3/3 真 MySQL**：①标准答案逐环节算对(率4/结转131600/FINISHED甲73600/WIP甲28400/UNIT乙100) ②全对100+错分配率隔离连环错90+提交幂等(同key只落一条) ③完工成本结转**真过账**(trialBalance 1405 期末=131600)+结转幂等返回原凭证。
- 验证：`mvn -f apps/api/pom.xml -pl finlab-bootstrap -am verify -Dsurefire.skip=true -Dit.test=CostAccountingIT -Dspring-boot.repackage.skip=true` → 3/3；**全反应堆 BUILD SUCCESS**（含并发 CashFlowTagging6/assistant25/audit3/ArchUnit7，零回归）。
- **并发观察（2026-06-16 同时段）**：S10 会话在加 assistant_config(V14)；另一会话给 `AccountingServiceImpl` 加了**现金流量强制标注**红线(CashFlowTagging/VOUCHER_CASHFLOW_UNTAGGED)——记账触及现金类科目须带现金流量项目。我的结转不涉现金科目，未受影响；但后续 S6 若有涉现金分录需带 cashFlowItemId。

## 前端 + 9/10 联调/E2E 落地记录（2026-06-17，重启系统后）
- **前端**（其他会话已停，单会话）：`modules/accounting/api/cost.ts`（**裸 fetch** 同 S10 范式，4 端点 + 视图类型 + costLineLabel）+ barrel 出口 `costApi`；`portals/student/workspace/CostWorkspace.vue`（复用 S3/S5 仿真壳，brand 蓝；四步:①制造费用分配 ②约当产量完工/在产品划分 ③产品成本计算单+提交判分 ④完工成本结转；判分后逐环节对错标签；**练习态交卷后标准答案精讲、考核态不展示标答**守红线；`示例建题`=建账激活+建题便于独立体验）；路由 `/student/cost` + StudentHome「成本核算实训」入口。inputs 加 `data-testid` 便于 E2E。vue-tsc 0 错 + vite build 绿（CostWorkspace chunk 12.83kB）。
- **重启系统**：停旧 8888(PID kill 解 jar 锁)→`mvn -pl finlab-bootstrap -am package -DskipTests` 重打 fat jar→`java -jar finlab.jar` 启动，Flyway 自动迁移至 **V16**（V15 cost_accounting 已入库本地 MySQL）→`pnpm dev` 起 5173。
- **E2E** `apps/web/e2e/cost-closure.spec.ts`（真后端 8888 + 真 MySQL）：学生登录→/student/cost→示例建题→填分配(率4/24000/16000)→约当产量划分(完工73600/58000·在产28400/0)→成本计算单(单位92/100·结转131600)→**提交判分 100.00/100（10/10 环节）**→完工成本结转过账(借1405/贷5001 金额131600)。**绿**；**全量 E2E 5/5 无回归**（cost-closure + grading-closure 3 + teacher-cases）。截图 `e2e/screenshots/cost-graded-100.png` / `cost-carry-forward.png`。
- **S6a 全栈真实闭环达成**（引擎→判分→服务→REST→前端→E2E 全绿）。剩 step11 复核整理；S6b–g 逐法加厚 + 教师出题页待后续。

## S6b 制造费用多分配标准 ✅（2026-06-17，全栈绿，TASK-028）
- **引擎基准无关化**：`CostProduct.laborHours`→`allocationBase`（引擎只按数值分配，与口径解耦）。纯枚举 `AllocationBasis`(accounting-api).baseOf 映射 5 口径(生产工时/机器工时/产量=完工+在产/直接人工成本/直接材料成本)——白盒可审，单测 `AllocationBasisTest` 3。
- DTO +machineHours/+allocationBasis；**V17** 加列；impl buildCase 按 basis 算 base。前端 `CostWorkspace` 建题前分配标准下拉(5选)，列头/公式随基准动态。
- 测试：域单测 23；**CostAccountingIT 4/4**(+机器工时率10)；重启 8888 至 V17；全量 E2E 7/7 绿。S6b 在 ADR-012 范围内（无新 ADR）。

## S6d 完工/在产品多方法 ✅（2026-06-17，全栈绿，TASK-030）
- 纯枚举 `WipValuationMethod`(api)：NOT_COUNT/EQUIVALENT_UNITS/MATERIAL_ONLY(材料按实物数量摊在产品、加工费全完工)/FIXED_WIP(固定额按各项比例摊回、完工=合计−固定额)。引擎重构 method-aware `splitProduct`，**向后兼容构造**(CostCase 默认约当、CostProduct 默认 fixedWipCost=0)使既有测试零改。
- DTO +wipMethod/+fixedWipCost；**V19** 加列(原 V18 与并发 S10 assistant_model 撞号→礼让 V19)。前端建题前划分方法下拉(4选)+FIXED_WIP 固定成本可编辑。
- 测试：域单测 26(CostAccounting7+Grading4+Basis3...)；**CostAccountingIT 5/5**(+FIXED_WIP)；重启至 V19；全量 E2E 8/8 绿。**定额比例法(QUOTA_RATIO)需定额数据模型，留后续**。

## S6c 辅助生产费用分配 ✅（2026-06-17，全栈闭环绿，TASK-032）
- **服务/IT/前端已补全**：契约 createAuxTask/auxStandardAnswer/submitAux + AuxTaskDto/AuxDeptDto；**V20** 5 表(task/dept/耗用矩阵/submission/answer)+5 PO/Mapper；`CostAccountingServiceImpl` 加 aux 三法(buildAuxInput PO↔DTO↔域)，判分复用 `CostAccountingGrading`(键 ALLOC:辅助:受益、VARIANCE:辅助)；`AuxAllocationController` /api/account-sets/{setId}/aux-tasks。前端 `AuxWorkspace.vue`(方法下拉+耗用矩阵+分配网格+判分+精讲)+路由/student/aux+入口。
- 测试：**AuxAllocationIT 3/3 真 MySQL**(直接法3500/972、全对100/错75/幂等、计划法差异780)；ArchUnit 8/8；重启至 V20；**aux-closure E2E 绿**(全量 10 passed，唯一 fail=并发 S7 tax)。
## S6e 分批法 ✅（2026-06-17，全栈绿，TASK-034）
- 分批法=成本对象按批次/订单（复用引擎）。净新增**跨期累计** `priorWipCost`(期初在产=上期转入,兼容构造品种法传0)：完工批次期初计入完工并结转、未完工批次本期+期初全部留存。**V23**(原 V22 与 S7 tax_cit 撞→礼让)。前端 `BatchWorkspace.vue`(method=BATCH)+/student/batch。
- 测试：域单测 32(CostAccounting8)；**CostAccountingIT 6/6**(+分批 完工51000/留存17000)；**batch-closure E2E 绿**。

## S6f 分步法 ✅（2026-06-17，全栈绿，TASK-036）
- **白盒引擎 `StepCosting` ✅ 绿**（逐步结转法/综合结转）：多工序顺序，每步 转入+本步费用 为成本池，约当**分两层**(转入+材料一次投入完工度1 / 加工费按完工度)划分完工(转出)与在产，完工转下步、末步出产成品。单测 `StepCostingTest` 3（两步无在产 产成品40000单位400 / 末步含在产 约当分层守恒 / 负费用拒绝）。
- **持久化/服务/REST ✅**：契约 createStepTask/stepStandardAnswer/submitStep + 视图 StepStepView/StepResultView；DTO StepDto/StepTaskDto；**V25**__step_costing.sql 4 表(step_cost_task/step/submission/answer，V24=并发 S7 tax_iit 已占→礼让 V25)+4 PO/4 Mapper；`CostAccountingServiceImpl` 加 step 三法(buildStepList PO→域、buildSteps DTO→域)，判分复用 `CostAccountingGrading`(键 TRANSFER:步/FINISHED:步/WIP:步/UNIT:步/FINISHED_GOODS/FINISHED_UNIT)，submit 幂等(账套×key)；`StepCostingController` /api/account-sets/{setId}/step-tasks。
- **前端 ✅**：`cost.ts` +step 接口/端点/stepLineLabel；`StepWorkspace.vue`(青色壳，逐步结转表+产成品汇总+判分+练习态精讲/考核态隐藏标答)+路由 /student/step+StudentHome「分步法成本」入口。vue-tsc 0 错。
- **联调/E2E ✅**：重打 fat jar→停旧 8888(解 jar 锁)→`java -jar finlab.jar` 启动，Flyway 迁移至 **V26**(V25 step_costing + 并发 V26 tax_surtax 同批应用)→`step-closure.spec.ts` 真后端+真 MySQL **判分100.00**(车间一转出32000/单位320·车间二完工32711.11/在产7288.89/产成品单位408.89)绿；**cost/aux/batch/step 4 族 E2E 全绿无回归**；ArchUnit 8/8。截图 `e2e/screenshots/step-graded-100.png`。
- **平行结转法(按产成品份额)需广义在产品模型，留后续**（同 S6d 定额比例法）。S6f 在 ADR-012 范围内（无新 ADR）。

## S6g 账上取数轨 ✅（2026-06-17，全栈绿，TASK-039）
- **数据源双轨之"账上取数"**：制造费用/生产成本归集额可从已记账账簿读取（与手工录入并列）。契约 `collectFromLedger(setId, period, overheadAccount?, productionAccount?)`+视图 `LedgerCollectView`；impl 注入 `ReportingService`，读 `trialBalance` 按科目代码**前缀汇总本期借方发生额**(兼容明细账户)，默认 5101/5001，**只读不改账**。REST `GET .../cost-tasks/ledger-collect`。前端 cost.ts +`ledgerCollect`；`CostWorkspace` 加「账上取数(5101/5001)」按钮 + 账上归集额读出。**无新建表/迁移**(纯读侧)。
- **E2E** `ledger-collect.spec.ts` 真后端+真 MySQL 绿：建账→浏览器内 fetch 记两张同期归集凭证(借5101=5000/借5001=60000)→账上取数读出 5000.00/60000.00；**cost/aux/batch/step/ledger 5 族全绿**。
- **踩坑**：并发双后端抢 8888(Empty reply，需只留一实例)；concurrent build 把 fat jar 打成瘦 jar(no main manifest，需重 package)；E2E 凭证须落工作区当前期间(session 默认 2026-03，须随 UI 期间动态取日期)；curl 中文摘要走 GBK 触发 0xbc(非真 bug，Playwright UTF-8 正常)；page.request 偶被 SPA 回退吞→改 page.evaluate 浏览器内 fetch。

## 教师成本核算出题页 ✅（2026-06-17，全栈绿，TASK-040）— S6 收尾
- **标准答案引擎算 + 教师可改**的教师侧：契约 `previewStandardAnswer(CostTaskDto)`/`previewStepStandardAnswer(StepTaskDto)`**纯计算不建账不落库**（抽 `toCostResultView`/`toStepResultView` 复用 standardAnswer 映射）；REST `CostAuthoringController` 挂 `/api/teaching/cost-authoring/**`——**复用既有 `/api/teaching/**→ROLE_TEACHER` 门控，未改 SecurityConfig**。前端 `TeacherCostCases.vue`（品种/分批/分步单选 + 参数表可增删改 + 「算标准答案」实时引擎预览）+ 路由 `/teacher/cost-cases` + 菜单项。
- **E2E** `teacher-cost-authoring.spec.ts` 真后端绿：教师登录→品种法默认→引擎算 分配率4/结转131600；切分步法→产成品32711.11/单位408.89；**cost/aux/batch/step/ledger/teacher 6 族全绿**；ArchUnit 8/8。
- **设计**：用无状态预览规避建账 RBAC/账套纠缠，与学生侧复用同一引擎零口径漂移。**S6 全部完成**（品种/分批/分步 + 多分配标准 + 多完工在产 + 辅助四法 + 数据源双轨 + 教师出题）；平行结转法/定额比例法留后续（需广义在产品模型）。

## S6c 历史（引擎检查点）：
- **白盒引擎 `AuxiliaryAllocation` ✅ 绿**（纯 Java，4 法）：DIRECT(按对外劳务量) / RECIPROCAL(交互率分配→交互后费用→对外分配) / ALGEBRAIC(**BigDecimal 高斯消元解联立**单位成本，不碰 double) / PLANNED(计划单价×耗用量 + 差异勾稽)。Input=辅助车间(归集/总供应/计划单价) + 基本受益单位 + 耗用矩阵；末位倒挤保守恒。
- 单测 `AuxiliaryAllocationTest` **5**：供电/供水算例——直接法精确(基本车间 P3500/W972)、交互/代数守恒于 5080、计划法差异勾稽(分配额4560+差异520=5080)、总供应量非正拒绝。
- **待续**：持久化(表+服务+真 MySQL IT)、前端页（辅助生产分配作为成本核算前置步，或独立页）。可并入既有 cost_task 体系或新表，step5/6 定。

## Plan 阶段功课（2026-06-16，开 S6 前摸地基）
**已有可复用，不重造：**
- 借贷平衡 / 过账 / 试算：`accounting-core/domain/Voucher`、`AccountingServiceImpl`（成本结转分录照旧走凭证引擎落账）。
- 账簿读侧：`ReportingService.subsidiaryLedger(setId, period, accountCode)` —— 取 5001 生产成本 / 5101 制造费用归集额。
- 期末结转范式：`ProfitCarryForward`（可参照写成本结转）。
- 辅助核算：`AuxiliaryService`（产品/部门可做核算项目维度）。
- 制造业 COA 已含 **1403 原材料 / 1405 库存商品 / 5001 生产成本 / 5101 制造费用**（扁平末级；如需基本/辅助生产、按产品/车间明细，建账或核算项目维度承载）。
- 双区+步骤+练习/考核双模式工作区壳（S3）。

**S6 真正净新增（白盒核算逻辑）：**
1. **费用归集**：材料/人工/制造费用归集到 生产成本 / 制造费用。
2. **制造费用分配**：按分配标准（生产工时 / 产量 / 机器工时 / 直接人工成本）分摊到各产品。
3. **辅助生产费用分配**（待 grill 定是否纳入）：直接分配法 / 交互分配法 / 计划成本分配。
4. **完工产品与在产品成本划分**（待 grill 定方法）：约当产量法 / 不计在产品 / 定额比例法 / 在产品按固定成本。
5. **产品成本计算单 + 计算方法**（待 grill 定）：品种法 / 分批法 / 分步法。
6. **确定性判分**（守红线：涉钱/分配/结转必确定性可审，AI 不计分；AI 诊断留后续）。

## grill-me 审讯纪要（逐题拍板，进行中）
（每问一答后追加到此处）
