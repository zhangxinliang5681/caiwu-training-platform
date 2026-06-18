# S11 教学组织闭环 — workpad（中断续跑）

> 立项见 spec.md（承 S0-S7 演示未落地审计，用户拍板 B 方案）。ADR-026。编排器 bootstrap `com.finlab.assignment`（复用 capstone/report/audit 范式，零 training 改动、零并发撞车）。

## 子切片进度
- [x] **S11-1 地基 + 纳税(TAX) 后端**（2026-06-18，TASK-057）：
  - [x] V31__domain_assignment.sql（assignment + assignment_submission 两表，tenantId+审计+乐观锁+软删；uk_assignment_student 幂等）
  - [x] `com.finlab.assignment`：AssignmentService（publish/list/软删/listStudentAssignments/startAssignment/listSubmissions）+ 2 PO/Mapper + AssignmentTeacherController(/api/teaching/assignments，ROLE_TEACHER 门控) + AssignmentStudentController(/api/assignments，CurrentContext.requireUserId 堵越权)
  - [x] TAX 域接通:publish 存 params_json → startAssignment 建账套(createAccountSet+期初 1002/4001+activate)+createVatTask → 学生在 TaxWorkspace 申报判分 → 编排器读 `latestVatScore(accountSet,period)` 并轨成绩册（**只读、不重算、AI 不计分、前端不传分防刷分**）
  - [x] ArchUnit 规则11 assignment_is_outermost + 规则8 tax 加 assignment 例外 → **11/11**
  - [x] AssignmentIT **2/2 真 MySQL**（发布→指派列表 NOT_STARTED→开始建账建任务+幂等→申报满分100→教师看板/学生列表 GRADED 100；软删后列表排除+开始抛 ASSIGNMENT_NOT_FOUND）
  - [x] **前端（2026-06-18 续做）**：①后端补 `TaxService.getVatTask(taskId)` 只读底稿(纳税人/销项/进项/留抵,不含答案)+ `GET /api/account-sets/{setId}/vat-tasks/{taskId}` + tax.ts getVatTask。②`modules/assignment`(api+barrel)。③`TeacherAssignments.vue`(发布纳税作业表单:纳税人/期初/销项进项可增删表 + 列表 + 软删 + 批改看板 dialog 读实时得分)+ 路由 `/teacher/assignments` + 菜单「域作业发布」。④`StudentAssignments.vue`(我的作业:列表+开始/继续→startAssignment→session.setContext→跳 `/student/tax?assignTask=&setId=`)+ 路由 + 菜单「我的作业」。⑤**TaxWorkspace 指派模式**:onMounted 读 assignTask/setId→getVatTask 加载底稿(source=assigned??sample)+「指派作业」徽标,直接作答(跳过自助建题),submit/缴款走既有任务。**前端 build 绿、tax 单测无回归**。**S11-1 纳税域端到端闭环可演示。**
- [x] **S11-2 成本(COST) 后端**（2026-06-18，承 ADR-026）：
  - [x] `CostAccountingService.latestCostScore(accountSetId,period)`（accounting-api 契约 + accounting-core 实现，读 CostSubmissionPO 最新分；**CostAccountingService 在 accounting-api 自由可依赖→无需 ArchUnit 例外**）
  - [x] 编排器注入 CostAccountingService + publishAssignment 放开 COST + buildDomainTask COST 分支（CostAssignmentParams[BigDecimal]→建账套+映射 CostTaskDto/CostProductDto[Money]→createTask）+ scoreOf COST→latestCostScore
  - [x] AssignmentIT +成本用例 **3/3 真库**（发布 COST→开始建账建任务→品种法标答满分100→看板并轨）；ArchUnit 11/11；cost 文件未被并发改
  - [x] **前端（2026-06-18，S11-4 一并）**：`CostAccountingService.getCostTask` 只读底稿+REST `GET …/cost-tasks/{taskId}`+cost.ts getCostTask；TeacherAssignments 加**域选择器 + 成本作业表单**（分配标准/在产品法/待分配制造费用 + 产品集可增删表）；CostWorkspace **指派模式**（SAMPLE 改 reactive，onMounted 读 assignTask/setId→getCostTask→Object.assign 覆盖题目+按产品重建答题键+「指派作业」徽标，跳过自助建题）；StudentAssignments DOMAIN_ROUTE +COST。**前端 build 绿、后端编译绿**。**成本域端到端可演示。**
- [x] **S11-3 出纳(CASHIER) 后端**（2026-06-18，承 ADR-026 + 补 ADR-009 缺口）：
  - **关键发现**：S5 的 `ReconciliationGrading`（ADR-009 规划的确定性判分）**写好却从未接线**——ReconciliationService 无 submit/score 入口、无得分落库（又一处"演示未落地"）。S11-3 先把它接通。
  - [x] **V32**（recon_standard + recon_standard_outstanding 子表 + recon_submission；**改用子表存未达项**避免 accounting-core 引 Jackson）
  - [x] ReconciliationService +`setReconStandard`/`gradeReconciliation`/`latestReconScore` + DTO；impl **抽 `compute()`**（reconcile 与判分共用取数+勾对，行为保持）+ 接 `ReconciliationGrading.grade`（学生录入数据确定性导出实际结果 vs 标准逐项比对，白盒、AI 不计分）+ 存分
  - [x] 编排器注入 CashierService+ReconciliationService + CASHIER 分支（建账+录企业方收付单+录对账单+设标准答案）+ scoreOf CASHIER→latestReconScore（accounting-api 自由依赖，无需 ArchUnit 例外）
  - [x] AssignmentIT +出纳用例 **4/4 真库**（发布 CASHIER→开始建账录数据设标准→全调平无未达对账判分100→看板并轨）；accounting-core 单测全绿（reconcile 重构无回归）；ArchUnit 11/11
  - [ ] **前端待做**（并入 S11-4）：CashierWorkspace 加「提交对账判分」+ 指派模式；教师出纳作业表单（对账单+标准答案）
  - **注**：跑回归发现 **CashierReconciliationIT 2 例报错**——并发 **ADR-013**（现金流量项目过账强制）打的，该 IT 凭证 setup 未补现金流量项目，**非本次 reconcile 重构**（错误在 postVoucher，reconcile 之前）；归 ADR-013 会话修，未擅动。
- [x] **S11-4 前端并轨收口**（2026-06-18）：**三域全部端到端可演示**。
  - 纳税✅ + 成本✅ + **出纳✅**（教师发布页**域选择器**[纳税/成本/出纳]各自参数表单 + 学生统一「我的作业」列表 + 各域工作区指派模式 + 教师批改看板读引擎得分）
  - 出纳前端：对账判分 REST `POST …/reconciliation/grade`（gradeReconciliation）+ cashier.ts `gradeReconciliation`(裸 fetch)+ CashierWorkspace 指派模式(读 setId+「指派作业」徽标)+「提交对账判分」按钮+得分显示 + 教师出纳作业表单(期初/对账单期末/标准调节后/调平权重 + 企业方收付单表 + 对账单明细表 + 标准未达账项表) + StudentAssignments DOMAIN_ROUTE +CASHIER
  - **前端 build 绿、后端编译绿**
  - [ ] **Playwright E2E**：隔离实例实跑（承 S8a/S10d 范式，throwaway 端口+独立库 Flyway 至 V32）——待补；后端 AssignmentIT 4/4 真库已覆盖三域闭环

> **✅ S11 教学组织闭环全部完成**：三域（纳税/成本/出纳）「教师发布→学生指派→自动判分→成绩并轨」端到端可演示。出纳侧额外**补上了 ADR-009 从未接线的 ReconciliationGrading 判分缺口**。剩 E2E 隔离实跑 + 出纳「学生自录对账单」精细化（当前编排器预置数据，学生对账+判分）。

## 关键架构（ADR-026）
- 编排器只调各域**公开接口**（accounting-api 建账 + tax/cost 建题 + 各域引擎判分），不碰任一域 infra/domain/core，**不改 training 内核**（submitTask 仅会计判分且并发期不可动）。
- 得分**按账套+期间服务端只读读取**各域引擎结果并轨（不存 score 列、按需实时取，承 capstone/S8b-2 范式）；状态 NOT_STARTED/IN_PROGRESS(已开始无分)/GRADED(读到分) 派生。
- params_json：域案例参数 JSON，按 domain 解释（TAX→TaxAssignmentParams：纳税人类型/期初银行/销项/进项/留抵）。

## 待探明（实现前）
- S11-2 cost：CostAccounting 的 submission/score 落库结构 + 加 latestCostScore getter（仿 latestVatScore）。
- S11-3 cashier：ReconciliationGrading 结果是否落库可读；accounting-api 暴露得分 getter。
- 前端：TaxWorkspace 如何接收"指派任务 id/账套"入参（vs 现自助 SAMPLE 建题）——加 query/route 参或 session 上下文。
