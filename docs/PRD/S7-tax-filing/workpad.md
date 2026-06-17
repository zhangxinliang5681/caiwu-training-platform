# S7 纳税申报实训 — 中断续跑工作台

> 会话中断时记录卡在第几步，下次会话读此文件续跑（CLAUDE.md §4 / §11）。

## 当前进度（2026-06-17 · S7a 增值税）

| 步 | 动作 | 状态 |
|----|------|------|
| 1 | grill-me 立项（spec.md + 模块影响清单 + 焦点清单） | ✅ Q1–Q5 拍板 |
| 2 | （跳过 HTML demo，直进 Vue） | — |
| 7a | 白盒引擎 VatCalculation + VatFilingGrading + 单测 | ✅ 9/9 绿 |
| 7b | 契约 TaxService + DTO + pom 依赖；V21 建表 | ✅ |
| 7c | TaxServiceImpl + infra(5 PO/Mapper) + 缴款过账(C06) | ✅ |
| 7d | TaxFilingIT（Testcontainers 真 MySQL） | ✅ 4/4 绿 |
| 7e | REST TaxController + ArchUnit 规则8 tax_is_outermost | ✅ 8/8 绿 |
| 4/8 | 前端 modules/tax(裸 fetch) + TaxWorkspace + 路由/入口 | ✅ vue-tsc+vite build 绿 |
| 5/10 | Playwright E2E（tax-closure.spec.ts） | ✅ 重启 8888(V21)+vite 实跑**通过**（建题→填申报表→判分100→缴款过账完税挂 C06）；全量 10/11，唯 1 为既有 demoLogin 瞬时登录 flake（轮到非 S7 的 standard-echo，环境性非回归） |
| 11 | §7 十问复核 | ✅ 见下 |
| 12 | Act 回写记忆（ADR-017/TASK-032/project-memory/术语 §4） | ✅ |

## §7 切片完成复核（10 问）

**系统设计**
1. module-map 需更新吗？ → finlab-tax 早在 module-map（外围域，依赖 accounting-api），本切片只是长肉，无新边界，**无需改**。
2. ubiquitous-language 有遗漏术语？ → 已补 §4：taxpayerType/outputVat/inputVat/priorCredit/endingCredit/levyRate + 应纳税额/缴款口径。✅
3. 是否引入浅层模块？ → 否。tax 复用核算引擎公开契约（postVoucher/CatalogService），自身只暴露 TaxService。
4. 跨模块内部 import？ → 无。tax 只依赖 accounting-api，不碰 accounting-core/他域 infra；ArchUnit 规则8 编译期强制。✅
5. project-memory 加约束？ → 已更新 finlab-tax 行/Flyway V21/ArchUnit 8/当前阶段。✅
6. decisions-log 补 ADR？ → ADR-017。✅

**客户对齐**
7. Vue 实现与设计一致？ → 跳过 HTML demo（用户拍板直进 Vue），复用 S3/S6 工作区壳，焦点清单 6 项全实现（纳税人类型切换/销项进项资料/算税判分/缴款 C06）。
8. customer-signoff 锁定项？ → 无签字底稿（同 S6/S10，用户口头拍板）。
9. 开放问题全实现？ → S7a 范围内全实现；超纲项（账上取数/CIT/IIT/优惠/附加税）已在 spec「不做的事」明列，留后续子切片。
10. 出现未确认的新视觉/交互？ → 无，沿用既有工作区范式。

## 关键约束备忘
- Flyway：V18=assistant_model / V19=cost_wip / V20=aux_allocation（并发占用）→ S7a 用 **V21__tax_vat.sql**。
- 缴款现金流量项目 = **C06「支付的各项税费」**（impl 注入 CatalogService 按 code 解析 id）。
- COA 模板已有 2221 应交税费 / 1002 银行存款，缴款无需改 COA。
- **并发教训（再现）**：ADR-016/TASK-031 被并发 S10d 占用 → 本切片顺延 **ADR-017/TASK-032/V21**；回写共享记忆前务必先重读。

## S7c 企业所得税（2026-06-17 续做，全栈闭环绿）

| 项 | 状态 |
|----|------|
| 白盒引擎 CitCalculation(应纳税所得额×25%,亏损按0) + CitGrading(逐环节隔离连环错) | ✅ 单测 7/7 |
| 契约 CitService + CitTaskDto；V22__tax_cit.sql(3 表) | ✅ |
| CitServiceImpl + infra(3 PO/Mapper) + 缴款 postVoucher 挂 C06 | ✅ |
| CitFilingIT 真 MySQL | ✅ 4/4（标答/隔离连环错/缴款过账 1002→795000/亏损 noTaxDue） |
| CitController /api/account-sets/{setId}/cit-tasks/**（ArchUnit 8/8 已覆盖 tax） | ✅ |
| 前端 CitWorkspace + tax.ts CIT 段 + 路由 /student/cit + 入口 | ✅ 我方 vue-tsc 零错（并发 BatchWorkspace 破坏不碍） |
| cit-closure E2E（重启 8888 至 V22 实跑） | ✅ 通过 |
| Act：TASK-033 / project-memory / 术语 §4（利润总额/调增减/应纳税所得额）；S7c 属 ADR-017 计划内不另立 ADR | ✅ |

## S7d 个人所得税（2026-06-17 续做，全栈闭环绿）

| 项 | 状态 |
|----|------|
| 白盒 IitTaxBracket(七级超额累进+速算扣除数) + IitCalculation + IitGrading | ✅ 单测 10/10 |
| 契约 IitService + IitTaskDto；V24__tax_iit.sql(3 表) | ✅ |
| IitServiceImpl + infra(3 PO/Mapper) + 缴款 postVoucher 挂 C06 | ✅ |
| IitFilingIT 真 MySQL | ✅ 4/4（标答18500/2290；隔离连环错；缴款 1002→97710；起征点以下 noTaxDue） |
| IitController /api/account-sets/{setId}/iit-tasks/** | ✅ ArchUnit 8/8 |
| 前端 IitWorkspace + tax.ts IIT 段 + 路由 /student/iit + 入口 | ✅ build 绿 |
| iit-closure E2E（重启 8888 至 V24 实跑） | ✅ 通过 |
| Act：TASK-035 / project-memory / 术语 §4（起征点/专项扣除/速算扣除数）；属 ADR-017 不另立 ADR | ✅ |

> S7 三税种（增值税 S7a / 企业所得税 S7c / 个人所得税 S7d）的「算税→申报→缴款→完税」闭环全部就位。

## S7e 附加税费（2026-06-17 续做，全栈闭环绿）

| 项 | 状态 |
|----|------|
| 白盒 SurtaxCalculation(城建/教育/地方教育附加) + SurtaxGrading(4 环节隔离连环错) | ✅ 单测 7/7 |
| 契约 SurtaxService + SurtaxTaskDto；V26__tax_surtax.sql(3 表) | ✅ |
| SurtaxServiceImpl + infra(3 PO/Mapper) + 计提(借6403/贷2221) + 缴款(借2221/贷1002挂C06) | ✅ 双凭证幂等 |
| SurtaxFilingIT 真 MySQL | ✅ 3/3（标答560/240/160/960；隔离连环错；计提6403=960；缴款1002→99040；双幂等） |
| SurtaxController /api/account-sets/{setId}/surtax-tasks/**（含 /accrual /payment） | ✅ ArchUnit 不破 |
| 前端 SurtaxWorkspace(3 步) + tax.ts 附加段 + 路由 /student/surtax + 入口 | ✅ build 绿 |
| surtax-closure E2E（重启 8888 至 V26 实跑） | ✅ 通过 |
| Act：TASK-037 / project-memory / 术语 §4（附加税费/城建税/计提）；属 ADR-017 不另立 ADR | ✅ |

> **修了真 bug**：计提与缴款两张凭证初版同凭证号撞 `uk_voucher_no`，改为计提 `taskId%50000`/缴款 `+50000` 分段（IT 暴露并验证）。

## S7f CIT 账上取数（双轨第二轨，2026-06-17 收口）

| 项 | 状态 |
|----|------|
| CitTaskDto + dataSource(MANUAL/LEDGER)；CitServiceImpl 注入 ReportingService，LEDGER 取利润表 netProfit | ✅ 零 COA 改动 |
| CitFilingIT 账上取数（做账→netProfit 60000→LEDGER 题取数） | ✅ CitFilingIT 5/5 真库 |
| 前端 CitWorkspace 数据源开关 + 账上取数自动做账 + 资料展示 | ✅ build 绿 |
| cit-ledger-closure E2E | ✅ 通过（做账→取数→判分100→缴款完税） |
| Act：TASK-041 / project-memory / 术语 §4（dataSource） | ✅ |

> 修两 bug：账上取数样例 P&L 凭证号撞 CIT 缴款号 → 改高位 90001/90002；并发期一次 fat jar `NoClassDefFoundError` → `clean package` 重打解决（代码无误）。

## S7 收口状态（2026-06-17）

S7 纳税申报实训本轮完成：**增值税(S7a) + 企业所得税(S7c) + 个人所得税(S7d) + 附加税费(S7e)** 四税目「算税→申报→（计提）→缴款→完税」全闭环 + **CIT 账上取数(S7f)** 双轨第二轨。tax 域单测 33、真库 IT 5 套（VAT/CIT/IIT/Surtax/CIT-ledger）、E2E 6 条。

**明确范围边界（非遗漏，刻意不做）**
- **VAT 销项/进项账上取数**：需拆 2221 应交税费销项/进项明细子科目（改 COA 模板 + 账簿层级），对共享系统侵入大、并发期高风险 → 留作「COA 子科目扩展」专项，届时一并支持 VAT/附加账上取数。
- 小规模季度起征点/小型微利分段优惠、季度预缴、滞纳金、多期留抵滚动、累计预扣预缴：spec §2「不做的事」已列，超纲。
- AI 诊断/反馈：依赖 S10 助教基建（作其薄消费者，AI 不计分）。
- 教师出题页：复用 S4 案例库范式，后续。

## 剩余 S7（后续子切片，均为上述边界项）
- S7 账上取数轨（从 2221 应交税费明细自动归集销项/进项，双轨第二轨）。
- S7b 小规模季度起征点/优惠；S7c 企业所得税 CIT；S7d 个人所得税 IIT。
- 附加税费（城建/教育费附加）/预缴/滞纳金；多期留抵滚动。
- AI 诊断/反馈（待 S10 基建作薄消费者，AI 不计分，同 S5b/S6 范式）。
- 教师出题页（复用 S4 案例库范式）。
- **Playwright tax-closure E2E 实跑**（需协调重启含 V21+TaxController 的统一 jar + vite）。
