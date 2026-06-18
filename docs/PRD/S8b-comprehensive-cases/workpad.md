# S8b 分行业综合案例 — workpad（中断续跑）

> 立项见 spec.md（grill-me 4 问拍板）。**ADR-022**（020=S9b/021=S9b-2 占，顺延 022）。编排器放 bootstrap `com.finlab.capstone`（复用 audit/report 范式）。
> 并发：S9a 报表导出（bootstrap com.finlab.report / ADR-019 / POI）；改 ArchitectureTest 前必重读。

## 分阶段
- [x] **S8b-1 地基+会计环节**（2026-06-17 完成，跨会话续跑：上一会话写后端达上限→本会话核对+补前端+测试+Act）：
  - [x] capstone 表 case/business_event（**未建 submission 表**——综合成绩按需从 grading 结果实时合成，ADR-022）+ V29__capstone.sql（含 tenantId+审计+乐观锁+软删+seed_key 幂等键）
  - [x] 种子工业品种法整月 8 笔业务包 CapstoneSeeder（**默认关闭** finlab.capstone.seed-on-startup 避污染并发 IT）
  - [x] 编排器 CapstoneService（只调各域公开接口：teaching.createCase/publishCase + grading.getResult）+ CapstoneController（/api/capstone/cases…）
  - [x] 综合成绩脚手架（先会计：compositeScore=会计分，税/分析 null 权重归一）
  - [x] ArchitectureTest 规则10 capstone_is_outermost（10/10 绿）
  - [x] 前端 modules/capstone（裸 fetch）+ CapstoneWorkspace.vue（选案例→业务事件清单→发布进会计工作区→综合成绩看板）+ 路由 /student/capstone + StudentHome 入口
  - [x] CapstoneIT 1/1 真 MySQL（建案例→发布会计环节→学生建账+8 笔做账→S2 判分 100→综合成绩 100，Flyway 至 V30）；前端 vite build 绿
  - [~] E2E 待隔离实跑（共享 8888 无 capstone 表/Controller，守"重启需协调"；后端 IT 真库已覆盖全链路）
- [x] **S8b-2 联动税+分析**（2026-06-18 完成，承 ADR-022 跟进，TASK-049）：
  - [x] tax/analysis 加只读 getter `latestVatScore`/`latestAnalysisScore`(accountSetId,period)——按账套+期间读该域最新 submission 分（未做 null）
  - [x] CapstoneService 注入 TaxService+FinancialAnalysisService；`compositeScore(caseId,studentTaskId,accountSetId)` 三域加权归一（Σ子分×权重÷Σ已完成环节权重，未做不计入分母）；CompositeScoreView taxScore/analysisScore→BigDecimal
  - [x] **服务端按账套+期间读真分、前端只传 accountSetId 不传分**（防刷分，守判分红线）；**不建 capstone_submission 表**（延续按需实时合成）
  - [x] ArchUnit 规则8/9（tax/analysis outermost）放宽加 `com.finlab.capstone..` 例外（仍守不碰其 infra/domain）→ 10/10 零回归
  - [x] Controller score +accountSetId 参；前端 capstone.ts capstoneScore(+accountSetId) + CapstoneWorkspace 三环节做账清单(会计/纳税/财务分析→各工作区)+综合成绩看板税/分析实时分
  - [x] CapstoneIT 扩三域联动用例 1/1 真库（会计100+税100+分析漏填<100→加权归一手算校验<100）；tax33/analysis14 单测无回归；前端 vite build 绿
  - [~] E2E 待隔离实跑（共享 8888 无 capstone/三域联动新端点，守"重启需协调"；后端 IT 真库已覆盖三域全链路）
- [x] **S8b-3 教师出题 + 商业业务包**（2026-06-18 完成，承 ADR-022，TASK-051）：
  - [x] `CapstoneAuthoringController` 挂 /api/teaching/capstone-authoring（复用 ROLE_TEACHER 门控，未改 SecurityConfig）：create/list/detail/软删；CapstoneController 移除公开 POST（建题改教师专属）
  - [x] 标答试算平衡校验 `validateStandardBalanced`（Σ借=Σ贷，不平→CAPSTONE_STANDARD_UNBALANCED，守借贷平衡红线）
  - [x] 软删：CapstoneCasePO +deletedAt（V29 表已有列无迁移）+ deleteCase + listCases/findBySeedKey/requireCase 加 isNull(deletedAt) 过滤
  - [x] 商业业务包 seedCommerce（COMMERCE 进销存 4 笔，期末试算平衡借贷各 356500，COMMERCE COA=COMMON+1405）；服务业 COA 模板未含留专项
  - [x] 前端 TeacherCapstoneCases.vue（列表+软删 / 新建表单：基本信息+权重实时合计+业务事件表+标答表+实时试算平衡提示禁不平提交）+路由+菜单+api 3 函数
  - [x] CapstoneIT 2/2 真库（三域联动 + 教师 CRUD/校验/软删）；ArchUnit 10/10；前端 build 绿
  - [~] E2E 待隔离实跑（共享 8888 无 capstone/teaching-authoring 端点，守"重启需协调"；后端 IT 覆盖）
  - **未做（留后续）**：综合案例 Update（改业务事件/标答需 teaching 标答更新级联，当前=软删旧+新建替换）；服务业 COA 模板/案例

> **✅ S8 全部完成**：S8a 财务分析（三大类11+发展能力4 比率/账上取数）+ S8b-1 会计环节闭环 + S8b-2 三域联动判分 + S8b-3 教师出题/商业包。剩 Update/服务业 COA 为专项增强。

## 关键架构
- 编排器 com.finlab.capstone 在 bootstrap；只调各域**公开接口**，不碰 infra/domain/core。
- ArchUnit：tax/analysis outermost 加 com.finlab.capstone 例外 + 新增 capstone_is_outermost。
- 行业无关：capstone_case.industry 字段；COA 模板 COMMON/MANUFACTURING/COMMERCE 已有，其他行业补模板留专项。
- 联动判分：综合分 = 会计×w1+税×w2+分析×w3（默认 50/25/25），各域确定性引擎算子分，AI 不计分。

## 待探明（实现前）
- teaching.publishCase / training / grading 公开接口签名；案例库表(training_case/case_standard_line)。
- 学生如何 start 任务、拿到 account_set；账套建账（COA 模板）入口。
