# S8b 分行业综合案例 — PRD（grill-me 立项）

> 切片定位：**分行业整月综合业务包**——学生在一个行业账套里走"建账→记账→报表→纳税→财务分析"全链路，系统**联动判分**（会计+税+分析合成总分）。对应 CLAUDE.md §12 S8、阶段三。
> 立项方式：grill-me 批量 4 问，用户拍板。承 S8a（ADR-018）的财务分析能力 + S7（ADR-017）纳税能力 + S2（ADR-004）会计判分。

---

## 1. grill-me 审讯纪要（拍板）

| # | 问题 | 决策 |
|---|------|------|
| Q1 | 怎么切、先做哪个最简闭环？ | **测试先做工业(MANUFACTURING)一个整月业务包**最简闭环；但**行业不限于工业/商业/服务业三种**——数据模型与流程必须**行业无关**，任意行业账目都能操作（行业是字段，受 COA 模板可用性约束）。 |
| Q2 | 业务包多少笔、单据怎么存？ | **精选 10-15 笔代表性业务**（覆盖采购/生产/销售/费用/计税/结转）+ **新建结构化「案例业务事件」表** `capstone_business_event`（落 finlab-capstone），学生按单逐笔做账。 |
| Q3 | 判分判到哪一环？ | **联动判分**：会计（S2 期末余额比对）+ 纳税（S7 增值税申报判分）+ 财务分析（S8a 比率判分）合成综合成绩（按权重）。 |
| Q4 | 案例与标准答案谁建、怎么入库？ | **系统种子预置 + 教师可改**：Flyway/seeder 内置标准行业案例包（业务事件+标准答案），教师端可复用/新增/编辑后发布。 |

---

## 2. 架构设计（关键：联动判分跨域 → 编排器 + 放宽 ArchUnit）

### 2.1 难点
S8a/S7 把 `analysis`、`tax` 设为**最外围域**（ArchUnit `analysis_is_outermost`/`tax_is_outermost`：除自身外无人可依赖）。但 Q3「联动判分」要把**会计+税+分析**三域结果合成总分，**必须有一个组件同时编排 training/grading/tax/analysis** → 必然依赖 tax/analysis → 与上述两条规则冲突。

### 2.2 决策（ADR-020）
- **综合实训编排器放 `bootstrap` 的 `com.finlab.capstone` 包**（复用 ADR-010 审计 / ADR-019 报表导出"跨切面编排放 bootstrap"范式，**零父 POM churn**、并发友好）。bootstrap 已在 classpath 持有全部域，可调它们的**公开接口**编排：
  - 会计任务：复用 `teaching.publishCase` / `training` 发布 + `grading` 期末余额判分（S2/S4 现成）。
  - 纳税任务：`tax.createVatTask` + 判分（S7a 现成）。
  - 分析任务：`analysis.createAnalysisTask`（+S8a-2 账上取数预填）+ 判分（S8a 现成）。
- **放宽 ArchUnit**：`tax_is_outermost`/`analysis_is_outermost` 允许的依赖方追加 `com.finlab.capstone..`（指定编排器例外）；新增 `capstone_is_outermost`（除 capstone 自身/bootstrap 外无人依赖 capstone）。**仍守**：capstone 只调各域**公开接口**，不碰任何域 `.infra`/`.domain`/`.core`（ArchUnit 继续守 infra 不外溢）。
- **行业无关**：`capstone_case.industry` 为字段；建账走既有 account_set + COA 模板。当前 COA 模板含 COMMON/MANUFACTURING/COMMERCE；其他行业需先补 COA 模板（留专项，不阻塞本切片——工业先跑通）。

### 2.3 数据模型（finlab-capstone，新 Flyway）
- `capstone_case`：综合案例（industry/title/period/默认模式/业务描述 + 各环节权重 + 关联的会计标准答案来源）。软删+乐观锁+审计+tenantId。
- `capstone_business_event`：案例业务事件（caseId/seq/日期/单据类型/业务摘要/建议金额或原始单据要素），学生据此逐笔做账。
- 学生侧：综合任务实例 + 三域子任务 id 关联 + 综合成绩（`capstone_submission`：accountingScore/taxScore/analysisScore/compositeScore + 权重）。

### 2.4 联动判分口径
综合成绩 = 会计分×w1 + 纳税分×w2 + 分析分×w3（w 之和=1，权重案例可配，默认 50/25/25）。各子分由**各域既有确定性引擎**算（会计=期末余额比对、税=VatFilingGrading、分析=FinancialAnalysisGrading），**AI 不计分**（承红线）。各子任务幂等。

---

## 3. 做的事 / 不做的事

### 做（S8b 总目标）
1. finlab-capstone 编排器（bootstrap 内）+ 两张案例表 + 一张提交表。
2. 种子预置 1 个**工业整月业务包**（10-15 笔事件 + 三环节标准答案/参数）。
3. 发布：一键为学生建账套 + 派发会计/纳税/分析三子任务（行业无关流程）。
4. 联动判分：合成综合成绩（会计+税+分析加权）。
5. 教师端：案例库可看/复用/新增/编辑综合案例（承 S4 案例库范式）。
6. 学生端：综合实训页（业务事件清单 + 三环节子工作区入口 + 综合成绩看板）。

### 不做（明确排除）
- **超出工业的其他行业 COA 模板扩充**（商业/服务业 COA 已有可加包；全新行业 COA 留专项）。
- 真实整月 30+ 笔全量业务（精选 10-15 笔）。
- 企业所得税/个税/附加税费联动（先只联动**增值税**；CIT/IIT/Surtax 留后续）。
- 跨域中间过程分（审核/岗位流转）计分；过程留痕沿用审计。
- AI 诊断/讲评（待 S10 消费者，不计分）。

---

## 4. 分阶段（体量大，分子切片，承 ADR-020）

- **S8b-1 地基 + 会计环节闭环**：finlab-capstone 编排器骨架 + `capstone_case`/`capstone_business_event`/`capstone_submission` 表 + 种子工业业务包 + 发布会计子任务（复用 teaching/training/grading）+ 综合成绩脚手架（先只会计权重）+ 前端综合实训页（业务事件清单 + 进会计工作区）+ 教师案例库读。ArchUnit 加 capstone 规则。
- **S8b-2 联动税+分析**：派发增值税子任务 + 财务分析子任务（账上取数预填）+ 三域合成综合成绩 + 前端三环节看板。放宽 tax/analysis outermost 规则在此生效。
- **S8b-3 教师出题 + 多行业**：教师端综合案例 CRUD（新增/编辑业务事件与标准答案）+ 商业/服务业业务包。

---

## 5. 模块影响清单

| 层 | 改动 | 说明 |
|----|------|------|
| `finlab-bootstrap` `com.finlab.capstone` | 新增编排 service/impl + PO/Mapper + controller + 种子 | 复用 audit/report 范式，无新模块、无父 POM churn |
| Flyway | **V29__capstone.sql**（写前重查最新号顺延）+ 种子工业业务包 | capstone_case/business_event/submission 表 |
| bootstrap `ArchitectureTest` | `tax_is_outermost`/`analysis_is_outermost` 加 `com.finlab.capstone` 例外 + 新增 `capstone_is_outermost` | **改前必重读**（S9a/并发在动） |
| `apps/web` | `modules/capstone`(裸 fetch)+`portals/student/.../CapstoneWorkspace.vue`(业务事件清单+三环节入口+综合成绩)+教师案例库读+路由+入口 | 复用工作区壳 |
| `docs/ubiquitous-language.md` | 加 §9 综合实训术语（capstoneCase/businessEvent/compositeScore 等） | 命名红线 |

---

## 6. 验收标准
- 后端：capstone 编排单测/IT（种子工业包发布→建账→三域子任务派发→联动判分合成）真 MySQL 绿；ArchUnit 含新 capstone 规则全绿；verify.sh exit 0。
- 前端：vue-tsc + vite build 绿；Playwright E2E 走完 工业综合案例发布→学生做账→（S8b-2 起）税/分析→综合成绩。
- §7 十问复核全过；Act 回写三层记忆 + ADR-020。
