# 🧠 财务综合实训平台 — 项目长期记忆

> **用途**：项目稳定事实、架构约束、红线、常见坑。每次任务开始读，事实变化时回写。
> 详细方法论见根 `CLAUDE.md`；ADR 见 `decisions-log.md`；近期任务见 `task-history.md`。

---

## 📋 项目基本信息

| 属性 | 值 |
|------|---|
| 项目名称 | 财务综合实训平台 |
| 项目类型 | B/S 多人在线财会综合实训系统（教学 SaaS） |
| 业务场景 | 职业院校财会专业实训：建账→记账→账簿报表→纳税→自动判分 |
| 对标 | 网中网（教学组织/判分）+ 用友/金蝶（业务内核） |
| 决策/签字人 | 学院教务/专业带头人 + 任课教师 |
| 当前阶段 | S0✅/S1✅/S2✅/S3✅/**S4✅**；S0-S4 已入库。并发推进：**S5a 出纳实训**(全栈+确定性判分绿，IT2/单测8；E2E 待；ADR-009；V11)、**S10 BizClaw 智能助教**(MVP 两端 100% 接通：学生 policy/engine/tools/service/web/ChatPanel/Anthropic 适配器；教师 草稿/学情/评语；**S10c 加固**=租户开关/额度前置裁决+会话审计+token 用量，ADR-007/008/011，V12/V14；**增强 C SSE 流式打字机**(POST+fetch 流+SseEmitter+ThreadLocal 透传)/**F 国产 provider**(OpenAiCompatLlmClient,OpenAI 兼容覆盖 DashScope/DeepSeek/Kimi)，ADR-015；待 D 真 key 实跑+E2E 协调重启 8888)、**S6 成本核算**(grill-me 立项 spec 拆 S6a–g；**S6a 品种法后端闭环绿**：白盒引擎 CostAccounting+判分 CostAccountingGrading 单测8/IT3 真库；制造费用分配+约当产量+完工在产品划分+结转走凭证引擎；同引擎双用算标答+判分，逐环节隔离连环错；ADR-012；**V15**；**前端 CostWorkspace + REST + Playwright E2E 全绿(2026-06-17 重启系统实跑:建题→分配→约当产量划分→判分100→结转过账)**；**S6b 制造费用多分配标准(AllocationBasis 5法,V17)/S6d 完工在产品多法(WipValuationMethod 4法,V19)/S6c 辅助生产分配四法(AuxiliaryAllocation 直接/交互/代数高斯消元/计划成本,V20,前端 AuxWorkspace) 均全栈闭环绿**；剩 S6e 分批/S6f 分步/S6g 账簿取数轨/教师出题页)、**S7 纳税申报**(grill-me 立项 ADR-017；S7a 增值税全栈:白盒 VatCalculation/VatFilingGrading 单测9+TaxFilingIT4 真库,一般+小规模,缴款走凭证引擎挂 C06,长肉 finlab-tax 外围域,ArchUnit 规则8,V21,前端 TaxWorkspace build 绿+**tax-closure E2E 实跑绿**；**S7c 企业所得税全栈:CitCalculation/CitGrading 单测7+CitFilingIT4 真库,缴款挂 C06,V22,前端 CitWorkspace+cit-closure E2E 实跑绿(重启 8888 至 V22)**；**S7d 个税全栈:IitTaxBracket 七级累进+IitCalculation/IitGrading 单测10+IitFilingIT4 真库,缴款挂 C06,V24,前端 IitWorkspace+iit-closure E2E 实跑绿**；**S7e 附加税费全栈(Surtax 单测7+IT3,计提+缴款双过账,V26,surtax-closure E2E 绿)**；**S7f CIT 账上取数(ReportingService.netProfit,CitFilingIT5,cit-ledger-closure E2E 绿)**；S7 三税四目+CIT账上取数闭环就位,VAT 销项/进项账上取数需扩 COA 子科目留专项)、**S8 财务分析**(grill-me 立项 ADR-018；**S8a 财务分析全栈**：**新建独立外围域 finlab-analysis**——白盒 FinancialRatio 三大类 11 比率(偿债/盈利/营运)+FinancialAnalysisGrading 单测9+FinancialAnalysisIT3 真库,同引擎双用逐比率隔离连环错 AI 不计分,**无过账故仅依赖 finlab-common→与 S6/S7 反应堆隔离**,ArchUnit 规则9 analysis_is_outermost,V27,前端 AnalysisWorkspace build 绿；**analysis-closure E2E 实跑绿(隔离实例 8889+独立库 finlab_s8+vite 5176,S10d 范式不扰共享 8888)**；**S8a-2 发展能力**(营收/净利润/总资产增长率+资本积累率 4 比率,需上期/期初对比项,引擎 FinancialData+DTO+PO 向后兼容构造,V28 加 4 列,单测11/IT4 真库,前端 15 比率分 4 类,analysis-closure E2E 15 比率实跑绿)；账上取数预填(S8a-2 第二轨,加 accounting-api)/S8b 分行业综合案例待续) |
| 主语言 | Java 17（后端）/ TypeScript（前端） |
| 后端框架 | Spring Boot 3.2.5 + MyBatis-Plus 3.5.7（Maven 多模块） |
| 前端框架 | Vue 3 + Vite + Element Plus + Pinia + vue-router |
| 数据库 | MySQL 8 + Flyway（V1…V26：V11 cashier / V12 assistant / V13 audit_log / V14 assistant_config / V15 cost_accounting / V16 course / V17 cost_allocation_basis / **V18 assistant_model** / V19 cost_wip_method / V20 aux_allocation / **V21 tax_vat** / **V22 tax_cit** / V23 cost_batch_prior_wip / **V24 tax_iit** / V25 step_costing / **V26 tax_surtax** / **V27 financial_analysis** / **V28 analysis_growth**）；规划 Redis |
| 测试 | JUnit 5 + Testcontainers(MySQL) + ArchUnit；前端 Vitest + Playwright |

---

## 🏗️ 架构概述

```
apps/web (Vue3)  ──/api 代理──▶  finlab-bootstrap (Spring Boot, 8888) ──Flyway──▶ MySQL
                                    └ 组装: accounting-api/core · grading · training
                                            tax · teaching · iam · common
packages/api-client = openapi-typescript 从 docs/openapi.yaml 生成的 TS SDK（勿手改）
```

### 核心特征
- **后端 Maven 多模块、一域一模块**；仅核算引擎拆 `accounting-api`(契约)+`accounting-core`(实现)，外围域只依赖 `-api`。
- **依赖方向双重保护**：Maven 物理强制（核心 classpath 无外围）+ bootstrap 里 ArchUnit **8 条规则**(+assistant/tax 最外围域断言)（无环 / accounting.core 不外溢 / 核心不认外围 / common 纯净 / **training.infra 不外溢 / grading.infra 不外溢**——外围域须经公开接口，S4 teaching 复用范式）。
- **前后端按域同构**：`web/src/modules/<域>` ↔ 后端 `finlab-<域>-*`；前端 `portals/<端>` 是整页/布局层（后端无此概念）。
- **领域纯净**：借贷平衡/结转/判分等领域逻辑用不依赖 Spring/DB 的纯 Java，持久化隔离在 `infra` 包。
- **请求上下文**：`CurrentContext`（common ThreadLocal，JwtAuthFilter set/clear）承载 tenantId/userId；服务取租户、控制器取当前用户（堵越权），未设时租户回退 1（便于服务层 IT 直调）。

---

## 🔄 核心业务流程（S1+S2 已打通）

```
教师发布任务 + 设标准答案(按科目期末余额+权重)
   │
学生开始作答 → 按行业模板建账(account_set) → 录期初+试算平衡 → 激活
   │
填多分录凭证(F7 科目参照, 实时借贷校验) → 记账过账(校验平衡/事务/幂等)
   │
账簿报表(科目余额表/明细账/三表/辅助/现金流量) ←─ 已记账凭证实时汇总
   │
提交 → 自动判分(学生账套期末余额 vs 标准答案, 结果比对计分) → 回写 student_task.score
   │
教师全班看板 → 人工复核改分(生效分 = 人工分 ?? 自动分, 保留自动分可追溯)
```

---

## 📦 核心模块

| 模块 | 说明 | 状态 |
|------|------|------|
| finlab-common | BaseEntity/Money(BigDecimal)/借贷平衡/租户账套上下文/异常 | ✅ |
| finlab-accounting-api / -core | 核算引擎契约 + 实现（coa/voucher/posting/ledger/report/period/aux/cashflow） | ✅ S1 |
| finlab-grading | 自动判分（期末余额结果比对）+ 人工复核改分 | ✅ S2 |
| finlab-training | 实训任务/学生作答/提交判分编排/教师看板改分 | ✅ S2 |
| finlab-teaching | 题库/案例库 + 案例发布为任务 + 进度看板 + 成绩统计（复用 training/grading 公开接口）+ **课程管理 CourseService(`/api/admin/courses`,ROLE_ADMIN,CRUD+软删,V16)** | 🔵 S4 + 课程管理(ADR-014) |
| finlab-tax | 纳税申报计税（增/所/个）——外围域长肉。**S7a 增值税**：白盒 VatCalculation(一般 销项-进项-留抵/小规模 简易征收)+VatFilingGrading(逐环节隔离连环错,AI 不计分)；TaxService 建题/标答/判分/缴款；缴款走 postVoucher(借2221贷1002 挂 C06)+**S7c 企业所得税** CitCalculation(利润总额+调增-调减→应纳税所得额×25%,亏损按0)+CitGrading+**S7d 个人所得税** IitTaxBracket(七级超额累进+速算扣除数)+IitCalculation+IitGrading；+**S7e 附加税费**(计提借6403贷2221+缴款挂C06)+**S7f CIT 账上取数**(dataSource=LEDGER 利润总额取自利润表 netProfit,双轨第二轨,零 COA 改动)；`/api/account-sets/{setId}/{vat,cit,iit,surtax}-tasks/**`；V21/V22/V24/V26 | 🔵 S7a 增值税+S7c 企业所得税+S7d 个税(ADR-017)；账上取数轨待续 |
| finlab-analysis | **财务分析实训（S8a/S8a-2，新建外围域）**：白盒 FinancialRatio **四大类 15 比率**(偿债 流动/速动/资产负债率/产权 · 盈利 毛利率/净利率/ROE/ROA · 营运 应收/存货/总资产周转 · **发展 营收/净利润/总资产增长率+资本积累率**,商 2 位 HALF_UP,分母 0 跳过,单位 MULTIPLE/PERCENT/TIMES;发展能力需上期/期初对比项,FinancialData/DTO/PO 向后兼容构造缺省按 0)+FinancialAnalysisGrading(逐比率隔离连环错,AI 不计分)；FinancialAnalysisService 建题/标答/判分(submit 幂等,**无过账**)；`/api/account-sets/{setId}/analysis-tasks/**`；V27+V28。**仅依赖 finlab-common→反应堆隔离**(账上取数 S8a-2 第二轨再加 accounting-api) | 🔵 S8a+S8a-2 发展能力(ADR-018)；账上取数/S8b 分行业案例待续 |
| finlab-iam | 认证(JWT/BCrypt) + 路径式 RBAC + 不相容职务分离(白盒) + DemoUserSeeder | ✅ S0 |
| finlab-assistant | 最外围域 BizClaw 助教：AssistantPolicy(防作弊白盒)/ConversationEngine(agentic loop)/ToolGateway(他域只读工具)/双轨 LlmClient SPI(Mock+Anthropic+**OpenAI 兼容/国产**)；学生 ask 编排+落库+幂等+失败留痕+**SSE 流式 askStream**；教师助手(草稿/学情/评语,只读不写判分)；**S10c 加固** AssistantConfigService(租户开关/额度,V14)+AssistantAuditService(会话审计/token,只读)；**S10d 模型自助配置** AssistantModelService(多模型注册+密钥 AES-GCM 加密入库+运行时按租户路由,V18)+LlmClientFactory(去 @ConditionalOnProperty 改工厂现建)；全挂 `/api/admin/assistant/**`(复用 /api/admin/** RBAC) | ✅ S10 MVP+加固+C/F/D 配置 ADR-007/008/011/015/016 |
| bootstrap `com.finlab.audit` | 操作审计：AuditInterceptor 自动记写操作(POST/PUT/DELETE /api/**)→audit_log(V13,只增不改)；`GET /api/admin/audit-logs`(ROLE_ADMIN)；动作标签 AuditActions 正则映射；旁路不侵入业务 service | ✅ ADR-010 |
| apps/web 三端 | student(工作区+成绩+错题本+助教 ChatPanel) / teacher(发布+标准答案+看板改分+AI 草稿/学情/评语) / admin(账套/模板/用户岗位/操作日志/智能助教配额审计) | ✅ S1/S2/S10 部分 |

---

## ⚠️ 关键约束（红线，违反即停）

1. **金额一律 `Money`（BigDecimal, 2 位, HALF_UP）**，严禁 float/double 参与金额计算（判分分数也用 BigDecimal）。
2. **记账前强制校验借贷平衡**，不平拒绝（`VOUCHER_UNBALANCED`）；账套任意时点满足 资产=负债+所有者权益、试算平衡。**现金流量项目强制标注**（ADR-013）：触及现金类科目(1001/1002)的分录须挂 `cashFlowItemId`，否则拒绝过账（`VOUCHER_CASHFLOW_UNTAGGED`）；全现金内部划转豁免。纯 Java `CashFlowTagging` 白盒可审。
3. **已记账凭证不可直接改**，只能反记账/红字冲销（保留教学考点与可追溯）。
4. **多租户 + 账套隔离**：业务表带 `tenantId`(学校)，学生数据再按 `accountSetId` 隔离，杜绝跨账套读写。
5. **审计 + 乐观锁**：`created/updated_at/by`、`deleted_at`(软删)、`version`(@Version)。
6. **幂等**：记账/期末结账/提交判分必须幂等（防重复过账与重复计分）。
7. OpenAPI 字段名严格用 `docs/ubiquitous-language.md` 英文标准词；PRD 必须写"不做的事"。
8. 禁止 `git push --force` 到 main；禁止直接 `gh pr merge`。DB 只走 Flyway；`packages/api-client` 勿手改。
9. **认证授权**：所有 `/api/**`（除 `/api/auth/**` 与文档）须带 Bearer JWT；口令 BCrypt 存储严禁明文；不相容职务分离（出纳↔记账/审核/主管、制单↔审核、记账↔审核）分配岗位前必校验。JWT 密钥/Demo 口令生产用环境变量覆盖。
   - **密钥入库政策（2026-06-17 ADR-016 调整）**：LLM provider 的 api-key 原"仅环境变量、严禁入库"，经用户决策**放宽为 AES-GCM 密文入库**（主密钥 `finlab.assistant.crypto-key` 仍走环境变量，DB 只存密文，服务层永不回显明文、只给掩码）。仅限助教模型密钥这一项；JWT 密钥/DB 口令等其余密钥仍走环境变量不入库。

---

## 🐛 已知问题 & 常见坑

| 编号 | 问题 | 解决方案 | 日期 |
|------|------|---------|------|
| 1 | Testcontainers 报 Status 400 "Could not find valid Docker environment"（本机 Docker 29.x） | 固定 docker-java `api.version=1.43`（父 POM 属性 `docker.api.version`，已写入 bootstrap failsafe） | 2026-06-15 |
| 2 | 后端 8080/8090 bind "in use" 但无监听者 | Windows 保留端口段 7998-8497/8591-8790，后端固定用 **8888**，vite 代理 /api→8888 | 2026-06-15 |
| 3 | 运行中后端锁 finlab.jar 致 repackage 失败 | 跑测试加 `-Dspring-boot.repackage.skip=true`（IT 不需 fat jar）；要重打 fat jar 先停后端进程 | 2026-06-16 |
| 4 | 改 Controller/DTO 后前端类型缺字段/路径 | 必须重跑 `OpenApiExportIT` 导出 openapi.yaml，再 `pnpm --filter @finlab/api-client generate` | 2026-06-16 |
| 5 | Playwright `playwright install` 走 npmmirror 404（无对应 CfT 构建） | 用本机 Edge `channel: 'msedge'`，免下载 Chromium | 2026-06-16 |
| 6 | pnpm 装依赖官方源 esbuild 超时 | `--registry=https://registry.npmmirror.com --fetch-timeout=600000` | 2026-06-15 |
| 7 | 加 Spring Security 后既有 MockMvc IT 401 | 类上加 `@WithMockUser`（spring-security-test）；E2E 改真 /api/auth/login 取 token；改后端 auth 须重打 fat jar 重启才生效 | 2026-06-16 |

---

## 🔧 开发环境

```bash
# 后端：连本机 MySQL(localhost:3306 root/abc123456@, createDatabaseIfNotExist 自动建 finlab)
mvn -pl finlab-bootstrap -am package -DskipTests        # 打 fat jar
java -jar apps/api/finlab-bootstrap/target/finlab.jar   # 8888, 启动自动 Flyway V1-V8
# 前端
pnpm --filter @finlab/web dev                           # 5173, 代理 /api→8888
# 自检
bash scripts/verify.sh                                  # exit 0 = OK
```
浏览器 http://localhost:5173 → 真 JWT 登录（种子账号 student/teacher/admin，口令 finlab123；id 固定 2023310101/1001/1）。
