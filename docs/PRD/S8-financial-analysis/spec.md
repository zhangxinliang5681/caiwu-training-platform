# S8 财务分析 + 分行业综合案例 — PRD（grill-me 立项）

> 切片定位：**财务报表分析**（财务比率/报表分析）+ 分行业综合案例。对应 CLAUDE.md §12 S8、阶段三。
> 立项方式：grill-me 审讯（批量 4 问，用户逐条拍板；跳过 HTML demo 直进 Vue，同 S6/S7/S10）。
> S8 体量大，拆 **S8a 财务分析**（先做）+ **S8b 分行业综合案例**（后续）。

---

## 1. grill-me 审讯纪要（拍板）

| # | 问题 | 决策 |
|---|------|------|
| Q1 | S8 怎么切、先做哪个最简闭环？ | **先做 S8a 财务分析**（读侧/判分），**S8b 分行业综合案例**拆后续（落 finlab-teaching 案例库）。 |
| Q2 | 财务分析做成什么形态？ | **完整实训判分闭环**（教师建分析题 → 学生填比率 → 确定性逐环节判分），同 S6/S7 范式。**非**只读展示。 |
| Q3 | 后端落哪个模块？ | **新建独立模块 `finlab-analysis`**（外围域，最干净的有界上下文，与 finlab-tax 平行）。用户明确"项目要做得更完美、学生能更好学到实操"，接受新增模块带来的父 POM/bootstrap/ArchUnit 改动（并发期改这些共享文件**前必重读**，避免覆盖 S6/S7）。 |
| Q4 | 财务比率覆盖哪几类？ | **四大类全做，分片**：S8a 覆盖 **偿债能力 + 盈利能力 + 营运能力**（均可从本账套报表数据推出）；**发展能力**（需多期数据）折入 **S8a-2**。 |

**按既有范式执行的默认项（已确认）**
1. **同一纯 Java 引擎双用**：`FinancialRatio` 既算教师标准答案、又算判分基准（零口径漂移，承 ADR-012/017）。
2. **确定性逐环节判分**：`FinancialAnalysisGrading` 逐比率加权 + **隔离连环错**（compareTo 忽略 scale），**AI 不计分**（承 ADR-009/012/017 红线；诊断留 S10 消费者）。
3. **练习/考核双模式**复用 S3/S6/S7 工作区范式（考核态不展示标答）。
4. **平台红线**全部适用：账套隔离（tenantId+accountSetId）、判分提交幂等、软删+乐观锁+审计字段、金额一律 Money(BigDecimal, 2 位 HALF_UP)。

---

## 2. S8a 财务分析最简闭环 — 功能范围

### 做的事（S8a）
1. **建题**（教师/示例）：一道财务分析题——给定**报表数据**（手工录入轨）：流动资产、存货、应收账款、资产总额、流动负债、负债总额、所有者权益、营业收入、营业成本、净利润。
2. **算比率（白盒引擎 `FinancialRatio`）**——三大类 11 个比率，金额 BigDecimal、商保留 2 位 HALF_UP、分母为 0 跳过该比率：
   - **偿债能力**：流动比率=流动资产/流动负债（倍）；速动比率=(流动资产−存货)/流动负债（倍）；资产负债率=负债总额/资产总额×100（%）；产权比率=负债总额/所有者权益（倍）。
   - **盈利能力**：销售毛利率=(营业收入−营业成本)/营业收入×100（%）；销售净利率=净利润/营业收入×100（%）；净资产收益率(ROE)=净利润/所有者权益×100（%）；总资产报酬率=净利润/资产总额×100（%，MVP 用净利润简化）。
   - **营运能力**：应收账款周转率=营业收入/应收账款（次）；存货周转率=营业成本/存货（次）；总资产周转率=营业收入/资产总额（次）。
3. **填表 + 判分**：学生逐比率填值 → 确定性逐环节加权判分、隔离连环错（每比率标准值由引擎从标准上游算出，独立比对）。
4. **前端 AnalysisWorkspace**：复用学生工作区壳，步骤：阅报表资料 → 填比率/提交判分。练习态交卷后标答精讲（含口径公式 + 单位），考核态不展示。

### 不做的事（S8a 明确排除）
- **发展能力**比率（营收增长率/资本积累率等，需多期/期初对比）——留 **S8a-2**。
- **账上取数**（从本账套科目余额表/三表自动归集报表项 → 预填）——留 **S8a-2**（Q2 双轨第二轨，需 accounting-api，届时再给 finlab-analysis 加该依赖）。
- **比率趋势/同业对比/杜邦分析图**——超纲。
- **比率文字解读/预警结论判分**——只判数值，文字解读留 AI 诊断（S10 消费者，不计分）。
- **分行业综合案例（S8b）**——整月业务包落 finlab-teaching 案例库，独立子切片。
- **AI 诊断/反馈**——待 S10 基建（同 S5b/S6/S7 范式，AI 不计分）。

---

## 3. 模块影响清单

| 层 | 改动 | 说明 |
|----|------|------|
| `apps/api/pom.xml`（父） | 注册 `<module>finlab-analysis</module>` + dependencyManagement 条目 | **并发期改前必重读**（S6/S7 可能同改父 POM/迁移号） |
| `finlab-analysis`（新模块 pom） | 依赖 **finlab-common**（Money/CurrentContext/异常）+ mybatis-plus + spring-webmvc + jackson + junit | **只依赖 common**，故 `mvn -pl finlab-analysis -am test` 与 S6/S7 反应堆隔离 |
| `finlab-analysis` 域（白盒，纯 Java） | `FinancialRatio`（算比率）+ `FinancialAnalysisGrading`（逐环节判分隔离连环错） | 同引擎双用算标答+判分；单测可逐行审 |
| `finlab-analysis` 契约 | `FinancialAnalysisService` 接口 + DTO（FinancialAnalysisTaskDto/视图） | 字段严格用术语表 §8 英文标准词 |
| `finlab-analysis` impl | `FinancialAnalysisServiceImpl`（建题/标答/提交判分） | 无缴款步骤（分析无过账）；提交幂等 |
| `finlab-analysis` infra | PO/Mapper（analysis_task + submission + submission_answer） | MyBatis-Plus，tenantId+accountSetId+审计+version |
| `finlab-analysis` web | `FinancialAnalysisController`（/api/account-sets/{setId}/analysis-tasks/**） | 复用 ctx 取租户/用户；默认 /api/** 认证 |
| Flyway | **V27__financial_analysis.sql**（V26=tax_surtax 已占，写前重查最新顺延） | analysis 任务/提交/作答 3 表 |
| bootstrap `pom.xml` | 加 `finlab-analysis` 依赖（运行期组装） | **改前必重读** |
| bootstrap `ArchitectureTest` | 加规则9 `analysis_is_outermost`（analysis 不被依赖、只 analysis 引 analysis）+ common 独立规则补 analysis | 当前 8 规则 → 9 规则；**改前必重读（S7 在动）** |
| `apps/web` | `modules/analysis`（api/index，裸 fetch）+ `portals/student/workspace/AnalysisWorkspace.vue` + 路由 `/student/analysis` + StudentHome 入口 | 裸 fetch（同 S6/S7 范式，避并发 SDK churn） |
| `docs/ubiquitous-language.md` | 加 §8 财务分析术语（currentRatio/quickRatio/assetLiabilityRatio/equityRatio/grossProfitMargin/netProfitMargin/returnOnEquity/returnOnAssets/receivableTurnover/inventoryTurnover/totalAssetTurnover 等） | 命名红线 |

---

## 4. Vue 焦点清单（替代 HTML demo，直接进 Vue 的视觉/交互重点）

1. **报表资料区**：左侧展示给定报表数据（资产负债表项 + 利润表项），金额右对齐 Money 格式。
2. **比率填列表**：按三大类分组（偿债/盈利/营运），每行=比率名 + 口径公式提示 + 输入框 + 单位（倍/%/次）；实时不算（提交后判分）。
3. **判分回显**：逐比率对错标签（CORRECT/WRONG/MISSING），练习态交卷后展开标答精讲（标准值 + 单位 + 公式），考核态隐藏。
4. 复用 S3/S6/S7 工作区外壳（任务条 + 模式标签 + 步骤导航 done/cur/lock）。

---

## 5. 验收标准（端到端真实跑通，不做 demo）
- 后端：`FinancialRatio`/`FinancialAnalysisGrading` 单测全绿（三大类 11 比率精确值、分母为 0 跳过、隔离连环错、幂等）；Testcontainers IT 真 MySQL（建题→引擎标准答案逐比率、判分全对 100/错率隔离连环错、提交幂等）。
- 前端：vue-tsc + vite build 绿；Playwright E2E 走完 建题→填比率→判分（练习态标答精讲）。
- ArchUnit 9/9（含新增 analysis 断言）；verify.sh exit 0。
- §7 十问复核全过；Act 回写三层记忆 + ADR-018。

---

## 6. S8a-2 / S8b（后续子切片，承本立项）

- **S8a-2 发展能力 + 账上取数**：加发展能力比率（营收增长率/资本积累率/总资产增长率，需期初或上期数据，由教师建题时给定上期项）；finlab-analysis 加 accounting-api 依赖，提供 `prefillFromBooks(accountSetId, period)` 从本账套科目余额表/三表自动归集报表项预填。
- **S8b 分行业综合案例**：工业/商业/服务业整月业务包（原始单据 + 标准答案模板），落 finlab-teaching 案例库（复用 ADR-006 范式），发布为 trainingTask 走 S1–S7 全流程实训。
