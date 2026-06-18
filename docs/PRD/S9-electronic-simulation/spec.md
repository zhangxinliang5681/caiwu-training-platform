# S9 电算化仿真 + 交付打磨 — PRD

> 路线图第四阶段（收官切片）。grill-me 立项，逐子切片走 CLAUDE.md §4 的 12 步。
> 决策人：学院教务/专业带头人 + 任课教师。立项日期：2026-06-17。

## 0. 切分与排序（grill-me Q1 拍板）

S9 原范围捆了 5 件性质迥异的交付物，拆成子切片逐个真实跑通（承 S6/S7/S8 范式）：

| 子切片 | 名称 | 性质 | 顺序 |
|--------|------|------|------|
| **S9a** | 报表导出 | 后端+前端具体特性（最具体、能端到端验收） | 1 ✅ 进行中 |
| S9b | 防作弊加固 | 部分已在考核模式落地，补齐 | 2 |
| S9c | 整班并发压测 | 验证活动（非功能），出压测脚本+报告 | 3 |
| S9d | 仿用友/金蝶界面 | 大块 UI 重塑（电算化仿真门面） | 4 |
| S9e | 部署上线 | 已有 deploy 骨架，做实 docker-compose 一键拉起 | 5 |

排序理由：从最具体、可立刻端到端验收的「报表导出」起步，风险递增、每步可验收；界面仿真最虚最后做；部署收尾。

## 1. S9a 报表导出（本子切片）

### 决策（grill-me Q2–Q4 拍板）
- **Q2 生成方/格式**：**后端 Apache POI → xlsx**（口径唯一权威、与 BigDecimal 红线一致）；**PDF 暂不做**（xlsx 老师可直接打开/存档，够用）。
- **Q3 范围**：全套核算账表——**科目余额表、资产负债表、利润表、现金流量表、明细账、辅助账**（成绩统计导出留 S9a-2）。
- **Q4 打包形态**：**单报表按需导出 + 全套多 sheet 打包，两端都做**。

### 架构归属（技术决策，ADR-019）
- 导出/POI 序列化属**基础设施**，**不污染 `accounting-core` 领域**。
- 新建 `finlab-bootstrap` 内 `com.finlab.report` 包（镜像 `com.finlab.audit` 范式，承 ADR-010）：
  - `ReportExportService`：只经 **`accounting-api` 的 `ReportingService`** 公开接口取数（不碰 core/infra），用 POI 构建 `XSSFWorkbook` → `byte[]`。
  - `ReportExportController`：下载端点，`ResponseEntity<byte[]>` + `Content-Disposition: attachment` + xlsx MIME。
- POI 依赖（`poi-ooxml` 5.3.0）**只进 bootstrap pom**，accounting-core 零改，**ArchUnit 零 churn**。
- 金额写 Excel **数值单元格**（`BigDecimal.value().doubleValue()` 仅用于展示序列化、非金额计算，不违红线）+ `#,##0.00` 数字格式，保持可求和。

### 端点
```
GET /api/account-sets/{setId}/reports/export?period=YYYY-MM&report=<type>[&accountCode=]
    → 单报表 xlsx。type ∈ trial-balance|balance-sheet|income-statement|cash-flow|subsidiary-ledger|auxiliary
      （subsidiary-ledger / auxiliary 需 accountCode）
GET /api/account-sets/{setId}/reports/export/workbook?period=YYYY-MM
    → 全套账表 xlsx（多 sheet：科目余额表/资产负债表/利润表/现金流量表/明细账(全科目堆叠)/辅助账(有辅助的科目)）
```
- 安全：落在既有 `/api/account-sets/**`（仅需认证）；学生导出本人账套、教师可导任意（租户隔离由 CurrentContext + 服务层保证）。
- 全套工作簿的明细账/辅助账：遍历科目余额表行的 accountCode，逐科目取数；明细账全科目堆叠到一个 sheet，辅助账仅收录返回非空辅助行的科目。

### 测试（§6 报表展示=灰盒）
- `ReportExportServiceTest`（纯单测，stub `ReportingService` 返回 fixture 视图）：导出 → POI 回读 → 断言 sheet 名 + 关键单元格（金额、表头、合计、勾稽）。无需 DB。
- 数据正确性已由 `ReportingServiceIT` 覆盖，导出只验序列化。
- 前端 build 绿；E2E（导出按钮点击触发下载）按需隔离实跑。

### 不做的事（S9a 边界）
- 不做 PDF；不做成绩统计/判分结果导出（→ S9a-2）；不做导入（只导出）；不做考核模式导出门禁（→ S9b 防作弊统一处理）；不做异步/大文件分片（整班批量导出 → S9c 压测时评估）。

## 2. S9b 防作弊加固（grill-me Q1 拍板：锁定先做，时间窗口拆 S9b-2）

### 现状勘察（已落地的防作弊）
助教考核全禁 + 交卷解锁标答（AssistantPolicy 白盒+单测）/ 越权防护规范（CurrentContext.requireUserId，不信客户端）/ 关键操作审计（提交/复核/助教提问）/ mode/status 服务端派生防伪造。

### 真·缺口（S9b 堵）
**考核模式提交判分后，后端无状态锁定**——学生可继续改凭证、重复提交（交卷后看判分结论哪科错→改凭证→重交刷分）。前端仅 UI 禁用，后端 `AccountingService.postVoucher`/`submitTask` 不校验 `student_task.status`。涉判分完整性，白盒红线级。

### 决策（S9b，ADR-020）
- **账套 LOCKED 终态**：复用 `account_set.status`（已有 BUILDING/ACTIVE/CLOSED），加 `LOCKED`——**无需 Flyway 迁移**。
- **锁定归属正确方向**：`accounting-api` 加 `AccountSetService.lock(setId)`（accounting-core 实现，幂等）；**training（→ accounting-api）在考核交卷判分后调用 lock**，不反向依赖。
- **accounting-core 强制**：`postVoucher` 在 `LOCKED` 时拒绝 → `EXAM_TASK_LOCKED`（守卫位于借贷平衡校验之前；反记账/红冲同走 postVoucher 一并拦截）。
- **training 强制**：`submitTask` 考核模式 `SUBMITTED/GRADED` 状态重复提交 → `EXAM_TASK_LOCKED`；判分后 `EXAM` → lock 账套。**练习模式不锁**（订正重做照旧）。
- **前端**：Workspace 考核交卷后提示「已锁定」+ 禁记账区（拦截在后端，前端仅呈现）。

### 不做的事（S9b 边界）
- 不冻结报表导出（读侧、存档合法，非作弊路径）；任务时间窗口/截止/超时强制提交 → **S9b-2**（需建表 V30 + 教师发布 UI + 后端超时校验）；凭证修改逐条履历审计 → 后续（现有 audit_log 已记「记账过账」操作级留痕）。
- **S9b-2 时间窗口**（ADR-021）：training_task +open/close/duration（V30 均可空），startTask 首次开始强制窗口（续做豁免）。**S9b-3 超时硬截止**（ADR-023）：@Scheduled 门控扫描超时考核→自动交卷判分锁账套。**防作弊三层闭环**。

## 3. S9c 整班并发压测（grill-me Q1 拍板：并发正确性 IT + k6 脚本产物）

### 形态
两层互补：**并发正确性 IT**（Testcontainers，CI 权威）+ **k6 吞吐基准脚本**（运维打活实例，按需）。

### 并发正确性（`ClassConcurrencyIT`）
- 整班 20 生线程同时开闸跑闭环（建账→激活→记账→提交判分）→断言**全员满分 + 各得独立账套**（账套隔离、无丢失更新、无串账）。
- 同生 8 路并发重复提交→断言**不损坏、判分结果单一稳定**（提交判分幂等在真并发下成立）。

### k6 脚本（`deploy/loadtest/class-closure.k6.js` + README）
- 给运维：N 个 VU 登录→拉任务→读账簿（只读闭环），出 QPS/p95/错误率，阈值化。写路径扩展见 README（需预置独立账号+账套，PRACTICE 任务避 S9b 锁定）。

### 不做的事（S9c 边界）
- 不在 CI 跑 k6（需活实例，守"重启需协调"，用隔离实例）；不压写路径默认脚本（需批量预置账号，留运维按 README 扩展）；不做分布式限流（→ Redis，承 ADR-008/011）。

## 4. S9d 仿用友/金蝶界面（用户指示：正常推进、不强求一比一）

纯前端 UI 打磨，把核心仿真屏（VoucherEntry 凭证录入）向用友/金蝶财务软件外观推进。已有 深蓝表头/双区/步骤/F7/大写金额/实时借贷校验，本次加最具辨识度的两处：
- **常用功能工具栏**（增行/删行/💾保存 实功能 + ✔审核/🖨打印 教学占位）——仿用友凭证工具条。
- **制单/审核/出纳/记账 签字行**——制单=当前登录用户，其余占位待办；呼应不相容职务分离（SoD）。

### 不做的事（S9d 边界）
- 不强求一比一（用户明示）；未做左侧科目树/顶部菜单等更重 skinning（可后续增量）；审核/打印为教学占位（真实审核走审核岗/教师）。视觉走查待隔离实例（build 已验类型/打包）。

## 5. S9e 部署上线（ADR-025）

把 S0 deploy 骨架做实，`docker compose up` 一键拉起 mysql+redis+api+web。
- **补 application-prod.yml**（堵死「compose 设 prod 但无 prod 配置」）：datasource 连容器 mysql（env 覆盖）、Flyway 迁 V1..V30、exam-sweep 默认开、密钥继承 env。
- **docker-compose 做实**：mysql healthcheck + api depends_on service_healthy + env 注入密钥 + **仅 web 暴露主机端口 8088、mysql/redis/api 走内网**（避本机 8080 保留/3306 占用）。
- Dockerfile.web npmmirror 源 + 根 .dockerignore；deploy/.env.example + README。

### 不做的事（S9e 边界）
- 不在本流程跑完整 docker build/up（多分钟联网构建，留运维按 README 执行；`docker compose config` 已验编排）；不做 K8s/CI-CD 流水线（单机 compose 交付）；不做 HTTPS/反代证书（机房侧）。

---

## ✅ S9 收官
S9a 报表导出 · S9b 防作弊三层（锁定+时间窗口+超时硬截止）· S9c 整班并发压测 · S9d 仿用友金蝶界面 · S9e 部署上线 **全部完成**。可选增量：S9a-2 成绩统计导出、学生端倒计时读真 duration、更重界面 skinning。
