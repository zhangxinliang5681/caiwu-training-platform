# S7 纳税申报实训 — PRD（grill-me 立项）

> 切片定位：增值税/企业所得税/个税 的「算税 → 申报表 → 缴款 → 完税」操作闭环。主白盒点 = **计税**。
> 对应 CLAUDE.md §12 S7、阶段三。能力**长肉到 finlab-tax**（外围域，依赖 accounting-api）。
> 立项方式：grill-me 审讯 5 问，用户逐条拍板（跳过 HTML demo 直进 Vue，同 S6/S10）。

---

## 1. grill-me 审讯纪要（Q1–Q5 拍板）

| # | 问题 | 决策 |
|---|------|------|
| Q1 | S7 怎么切、先做哪个最简闭环？ | **拆 S7a–x，先做增值税 S7a**（同 S6 拆法）。S7a = 增值税端到端最简闭环。CIT/IIT 逐子切片加厚。 |
| Q2 | 计税依据数据源？ | **双轨、先手工录入（S7a）**。学生手工填销项/进项 → 算应纳税额。账上取数（从 2221 应交税费明细自动归集）留后续子切片。 |
| Q3 | 增值税覆盖哪种纳税人类型？ | **一般纳税人 + 小规模都做**。引擎按 `taxpayerType` 分两套口径：一般（销项−进项−留抵、多档税率）/ 小规模（简易征收、不抵扣进项）。 |
| Q4 | 缴款环节怎么落账？ | **走 S1 凭证引擎过账**（复用 `AccountingService.postVoucher`）：借 2221 应交税费 / 贷 1002 银行存款。触及现金类 1002 → 按 **ADR-013 现金流量强制红线**挂 **C06「支付的各项税费」**。重算幂等、已生成缴款凭证走幂等返回（守"已记账凭证不可直改"）。 |
| Q5 | 模块归属？ | **长肉到 finlab-tax**（外围域，已在父 POM/bootstrap 注册，无需动父 POM）。ArchUnit 加 tax 外围域断言。**不**并入 accounting-core（tax 已存在，并入违背原始边界）。 |

**按既有范式执行的默认项（已确认）**
1. **练习/考核双模式**复用 S3/S6 工作区范式（考核态不展示标答）。
2. **标准答案 = 同一引擎算草稿 + 教师可手工覆盖**（ADR-012 零口径漂移）。
3. **计税判分确定性**：纯 Java 引擎逐环节加权比对 + 隔离连环错，**AI 不计分**（承 ADR-009/012 红线；诊断留后续）。
4. **平台红线**全部适用：账套隔离（tenantId+accountSetId）、幂等（算税提交/缴款）、软删+乐观锁+审计字段、金额一律 Money(BigDecimal)。

---

## 2. S7a 增值税最简闭环 — 功能范围

### 做的事（S7a）
1. **建题**（教师/示例）：一道增值税申报题——纳税人类型、所属期、销项明细（不含税销售额×税率，多档）、进项明细（可抵扣进项税额）、上期留抵；小规模题为销售额明细×征收率。
2. **算税（白盒引擎）**：
   - 一般纳税人：销项税额合计 = Σ(不含税销售额×税率，逐行 2 位 HALF_UP)；进项税额合计 = Σ可抵扣进项；本期应纳税额 = max(0, 销项−进项−上期留抵)；期末留抵 = max(0, 进项+上期留抵−销项)。
   - 小规模：不含税销售额合计 × 征收率 = 应纳税额（不抵扣进项、无留抵）。
3. **申报表 + 判分**：学生提交逐环节作答（销项/进项/应纳税额/期末留抵 或 小规模的销售额合计/应纳税额）→ 确定性逐环节加权判分、隔离连环错。
4. **缴款过账**：应纳税额 > 0 时生成缴款凭证（借 2221 / 贷 1002，挂 C06）；幂等。filingStatus：PENDING→DECLARED→PAID。
5. **完税凭证**：缴款过账成功即视为完税（返回缴款凭证 id 作完税凭证号载体）；应纳税额=0（留抵/无税）不缴款，直接 DECLARED 终态。
6. **前端 TaxWorkspace**：复用学生工作区壳，步骤：填申报底稿 → 算税/提交判分 → 缴款过账 → 完税。练习态交卷后标答精讲，考核态不展示。

### 不做的事（S7a 明确排除）
- **账上取数**（从核算账自动归集销项/进项）——留 S7 账上取数子切片（Q2 双轨的第二轨）。
- **企业所得税 CIT / 个人所得税 IIT**——留 S7b/S7c。
- **小规模季度起征点减免、加计抵减、即征即退、留抵退税**等优惠口径——超纲。
- **预缴、附加税费（城建/教育费附加）、滞纳金**——留后续。
- **多期连续留抵滚动**（仅支持单期"上期留抵"入参，不做跨期自动结转）。
- **AI 诊断/反馈**——待 S10 基建作薄消费者（同 S5b/S6 范式，AI 不计分）。
- 电子申报对接税局、真实申报表 PDF 导出——超纲。

---

## 3. 模块影响清单

| 层 | 改动 | 说明 |
|----|------|------|
| `finlab-tax` (pom) | 加 mybatis-plus / spring-webmvc / jackson / junit 依赖 | 现仅依赖 accounting-api；长肉需持久化+web |
| `finlab-tax` 域（白盒，纯 Java） | `VatCalculation`（算税）+ `VatFilingGrading`（逐环节判分隔离连环错） | 同引擎双用算标答+判分；单测可逐行审 |
| `finlab-tax` 契约 | `TaxService` 接口（现为空）+ DTO（VatTaskDto/SalesLine/InputLine/视图） | 字段严格用术语表 §4 英文标准词 |
| `finlab-tax` impl | `TaxServiceImpl`（建题/标答/提交判分/缴款过账） | 缴款注入 `AccountingService`+`CatalogService`（解析 C06 id） |
| `finlab-tax` infra | PO/Mapper（vat_filing 任务 + 明细 + 提交 + 作答行） | MyBatis-Plus，tenantId+accountSetId+审计+version |
| `finlab-tax` web | `TaxController`（/api/account-sets/{setId}/vat-tasks/**） | 复用 ctx 取租户/用户 |
| Flyway | **V20__tax_vat.sql**（V19 已被并发占，顺延 V20） | vat 任务/销项/进项/提交/作答 表 |
| bootstrap `SecurityConfig` | 加 `/api/tax/**` 或沿用 anyRequest().authenticated()（业务级裁决） | **改前先 Read**（并发 S6/S10 在动） |
| bootstrap `ArchitectureTest` | 加 tax 外围域断言（tax 不被依赖、只引 accounting-api、不碰他域 infra） | 当前 7 规则 → 8 规则 |
| `docs/openapi.yaml` + `packages/api-client` | OpenApiExportIT 重导 + regen SDK | 生成物勿手改，走重导 |
| `apps/web` | `modules/tax`（api/types/index）+ `portals/student/workspace/TaxWorkspace.vue` + 路由 `/student/tax` + StudentHome 入口 | 裸 fetch 或 SDK（视并发，参 S6 范式） |
| `docs/ubiquitous-language.md` | §4 已有 vat/taxBasis/taxPayable/filingStatus 等；按需补 taxpayerType/levyRate/endingCredit/outputVat/inputVat | 命名红线 |

---

## 4. Vue 焦点清单（替代 HTML demo，直接进 Vue 的视觉/交互重点）

1. **申报底稿区**：纳税人类型切换（一般/小规模）→ 表单字段动态切换（一般显销项明细+进项明细+上期留抵；小规模显销售额明细+征收率）。
2. **销项/进项明细表**：可增删行；销项行 = 不含税销售额 + 税率下拉(13%/9%/6%)，实时显示该行销项税额。
3. **算税结果卡**：销项合计/进项合计/上期留抵/本期应纳税额/期末留抵，金额右对齐、Money 格式。
4. **判分回显**：逐环节对错标签（CORRECT/WRONG/MISSING），练习态交卷后展开标答精讲，考核态隐藏。
5. **缴款步骤**：应纳税额>0 显"缴款过账"按钮 → 生成凭证后显凭证号 + 现金流量项目 C06 标注 + filingStatus 流转徽标。
6. 复用 S3/S6 工作区外壳（任务条+模式标签+步骤导航 done/cur/lock）。

---

## 5. 验收标准（端到端真实跑通，不做 demo）
- 后端：VatCalculation/VatFilingGrading 单测全绿（一般+小规模两套口径、留抵分支）；Testcontainers IT 真 MySQL（算税逐环节、判分全对 100/错率隔离连环错、缴款真过账 trialBalance 反映 2221 减/1002 减、缴款幂等、现金流量项目 C06 挂接生效）。
- 前端：vue-tsc + vite build 绿；Playwright E2E 走完 建题→填底稿→算税判分→缴款过账→完税。
- ArchUnit 8/8（含新增 tax 断言）；verify.sh exit 0。
- §7 十问复核全过；Act 回写三层记忆 + ADR。

---

## 6. S7c 企业所得税（续做子切片，承 ADR-017）

> S7a 增值税之后续做 S7c 企业所得税，沿用 S7 已锁方法论（手工录入轨、确定性逐环节判分 AI 不计分、缴款走凭证引擎挂 C06、长肉 finlab-tax），不另立 ADR。

**做的事（S7c）**
- 计税链（手工录入轨）：应纳税所得额 = max(0, 利润总额 + 纳税调整增加额 − 纳税调整减少额)；应纳所得税额 = 应纳税所得额 × 税率（默认 25%）。亏损按 0 计税。
- 申报 + 判分：学生填 应纳税所得额 / 应纳所得税额（2 环节），确定性逐环节加权 + 隔离连环错。
- 缴款过账：应纳税额 > 0 生成缴款凭证（借 2221 / 贷 1002 挂 C06）；幂等；亏损/无税 noTaxDue 停 DECLARED。
- 前端 CitWorkspace（汇算清缴资料 + 申报表填列 + 缴款完税）；路由 /student/cit。

**不做的事（S7c 明确排除）**
- 亏损弥补结转（5 年）、小型微利分段优惠、研发费用加计扣除等专项口径——留后续。
- 季度预缴、汇算清缴补退税差额——留后续。
- 账上取数（利润总额从本年利润/利润表自动取）——与 VAT 账上取数轨一并留后续。

**产出**：CitCalculation/CitGrading（单测 7）+ CitService/Impl + V22__tax_cit.sql（3 表）+ CitController + CitFilingIT（真库 4）+ 前端 CitWorkspace + cit-closure E2E。
