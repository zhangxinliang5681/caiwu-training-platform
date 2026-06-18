# S11 教学组织闭环——出纳/成本/纳税 发布→指派→判分→成绩并轨（PRD / grill-me 立项）

> 切片定位:补齐 **S5 出纳 / S6 成本 / S7 纳税** 的「教师发布→学生待做→自动判分→成绩看板」闭环——目前这三域只有学生从首页按钮自助跑固定样例(白盒引擎都真,但**教学组织那一层没落地**),教师无法指派、得分不进统一成绩册。对标 S2 会计已有的完整闭环。
> 立项方式:承上一轮 S0-S7 演示未落地审计,用户拍板「B 方案:三域一起补齐,分子切片」。

---

## 1. 问题与现状

| 域 | 学生入口 | 教师指派 | 得分去向 |
|----|---------|---------|---------|
| S2 会计 | 教师发布→`listStudentTasks`→Workspace | ✅ publishTask | ✅ student_task.score → 成绩册/批改看板 |
| S5 出纳 | 首页按钮→CashierWorkspace 自助样例 | ❌ 无 | ❌ 不进成绩册 |
| S6 成本 | 首页按钮→CostWorkspace 自助样例 | ⚠️ TeacherCostCases 仅预览标答、不发布 | ❌ 不进成绩册 |
| S7 纳税 | 首页按钮→TaxWorkspace 自助样例 | ❌ 无 | ❌ 不进成绩册 |

---

## 2. 架构决策(关键:为何不并入 training_task)

### 2.1 难点
- training 的 `submitTask` 走的是**会计期末余额判分引擎**(S2);成本/纳税/出纳判分引擎完全不同(CostAccountingGrading / VatFilingGrading / ReconciliationGrading),无法共用 submitTask。
- 若把域任务塞进 `training_task` 并让 training 按类型分派判分,会使 **training 反向依赖 tax/cost/accounting-core**,破坏依赖方向与 ArchUnit 边界。
- **并发约束**:training 域正被 S9b-2/b-3 会话改(ExpiredExam/时间窗口),现在动 training 内核必撞车。

### 2.2 决策(ADR-026 待补):新建 `com.finlab.assignment` 编排器(bootstrap)
- **复用 capstone(ADR-022)/report(ADR-019)/audit(ADR-010)「跨切面编排放 bootstrap、只调各域公开接口」范式**——bootstrap 已持有全部域。**零 training 改动、零并发撞车、各域自判分守边界**。
- 编排器负责:教师发布域作业 → 学生指派列表 → 开始(建账套+建域任务) → 学生在既有域工作区作答判分 → 编排器**读各域得分并轨成绩册**(复用 `TaxService.latestVatScore` 式只读 getter;成本/出纳补同款 getter)。
- **ArchUnit**:新增 `assignment_is_outermost`(除自身/bootstrap 外无人依赖);仍守只调各域公开接口、不碰 infra/domain/core;按需在 tax/cost/accounting-api outermost 规则加 `com.finlab.assignment..` 例外(同 capstone 范式)。

### 2.3 数据模型(finlab-assignment,新 Flyway V31)
- `assignment`:域作业(domain=CASHIER/COST/TAX、title、period、mode、industry、params_json 域案例参数、open/close 可选、tenantId+审计+乐观锁+软删)。
- `assignment_submission`:学生作答(assignment_id、student_id、account_set_id、domain_task_id、score、status NOT_STARTED/IN_PROGRESS/GRADED、tenantId+审计+乐观锁)。**成绩册即此表**。

### 2.4 判分与并轨口径
- 各子分由**各域既有确定性引擎**算(出纳=ReconciliationGrading、成本=CostAccountingGrading、纳税=VatFilingGrading),编排器**只读不重算、AI 不计分**(承红线)。
- 编排器按 account_set_id+period **服务端权威读取**该域最新得分写入 `assignment_submission.score`(或读时合成),**前端不传分**(防刷分,承 S8b-2 范式)。

---

## 3. 做的事 / 不做的事

### 做
1. `com.finlab.assignment` 编排器 + `assignment`/`assignment_submission` 两表 + ArchUnit 规则。
2. 教师发布域作业(参数表单)+ 列表 + 软删(挂 `/api/teaching/assignments`,复用 ROLE_TEACHER 门控)。
3. 学生指派作业列表(`/api/assignments`)+ 开始(建账套+建域任务)+ 进既有域工作区作答。
4. 域工作区**加载指派参数**(替代硬编码 SAMPLE)+ 作答判分后**得分回流** assignment_submission。
5. 成绩并轨:教师作业批改看板(读 assignment_submission)+ 学生「我的作业」统一列表。

### 不做(明确排除)
- 不改 training_task / S2 会计闭环(已闭环,保持)。
- 不做跨域综合加权(那是 S8 capstone 的事;本切片是**单域作业**指派)。
- 服务业等缺 COA 模板的行业留专项。
- 域工作区的"自助样例"入口保留(教学便利,与指派并存)。

---

## 4. 分子切片(承 ADR-026)

- **S11-1 地基 + 纳税(TAX)**:assignment 编排器骨架 + 两表(V31) + ArchUnit 规则 + 教师发布增值税作业 + 学生指派列表 + 开始(建账套+建 VAT 任务) + 得分回流(latestVatScore) + 教师批改看板读 submission。后端 IT 全链路真库。
- **S11-2 成本(COST)**:tax 加 `latestCostScore` getter;编排器 COST 分支(发布成本作业→建账套+建成本任务→CostAccountingGrading 得分回流)。
- **S11-3 出纳(CASHIER)**:accounting-api 加出纳/对账得分 getter;编排器 CASHIER 分支。
- **S11-4 前端并轨**:教师发布页(三域参数表单)+ 学生「我的作业」统一列表 + 各域工作区接指派参数 + 得分回流接通;Playwright E2E。

> 体量大,逐子切片走 12 步;前端在 S11-4 统一收口(或各子切片带最小前端,按推进节奏定)。

## 5. 模块影响清单

| 层 | 改动 |
|----|------|
| `finlab-bootstrap` `com.finlab.assignment` | 新增编排 service/impl + 2 PO/Mapper + teacher/student controller |
| Flyway | **V31__domain_assignment.sql**(写前重查最新号顺延) |
| `finlab-tax`(S11-2)/`finlab-accounting-api`(S11-3) | 加只读得分 getter(latestCostScore / 出纳对账分) |
| `ArchitectureTest` | +`assignment_is_outermost`;tax/cost/accounting outermost 加 assignment 例外 |
| `apps/web` | `modules/assignment` + 教师发布页 + 学生「我的作业」+ 各域工作区接指派参数(S11-4) |

## 6. 验收标准
- 后端:AssignmentIT 真库全链路(发布→指派→开始→域作答判分→得分回流→看板)绿;ArchUnit 含新规则全绿;verify.sh exit 0。
- 前端:教师能发布三域作业、学生能在统一列表看到并完成、得分进成绩册;vue-tsc+build 绿;E2E。
- §7 十问复核 + Act 回写三层记忆 + ADR-026。
