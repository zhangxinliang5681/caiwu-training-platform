# 模块地图与边界（Module Map）

> 财务综合实训平台 · 模块职责、对外契约、依赖方向的唯一权威。
> CLAUDE.md 第 2 节必读；红线"禁止跨边界 import"以本文件为准，由 bootstrap 的 ArchUnit 测试校验。
> 模块名与《ubiquitous-language.md》的限界上下文一致；前后端域名一一对应。

---

## 1. 后端模块清单（Maven 多模块）

| 模块 | 职责 | 对外契约（别人只能用这些） | 不该做 |
|---|---|---|---|
| `finlab-common` | 横切：BaseEntity(tenantId+审计+version)、Money(BigDecimal)、借贷平衡/大写金额工具、幂等、租户/账套上下文、全局异常 | 全部公共类型与工具 | **不得依赖任何业务模块** |
| `finlab-accounting-api` | ★核算引擎**契约**：接口 + DTO + 领域事件（如 `VoucherPostedEvent`） | 接口 + DTO + 事件 | 不含实现 |
| `finlab-accounting-core` | ★核算引擎**实现**：coa/voucher/posting/ledger/report/period；借贷平衡等领域逻辑纯 Java 可单测，持久化隔离在 infra | — （只经 accounting-api 暴露） | **不得依赖 tax/training/grading/teaching/iam** |
| `finlab-iam` | 认证/授权/岗位 RBAC/账套 | iam 公开接口 | 不掺业务核算 |
| `finlab-grading` | 自动判分引擎：标准答案比对、计分、错误定位 | grading 公开接口 + DTO | 不直接改账（读 accounting-api） |
| `finlab-tax` | 纳税申报计税（增/所/个）、申报缴款 | tax 公开接口 | 取数走 accounting-api |
| `finlab-training` | 实训任务/案例库/账套实例/作答提交 | training 公开接口 | 不含判分逻辑（调 grading） |
| `finlab-teaching` | 教师端：发布/题库/进度/复核改分/统计 | teaching 公开接口 | — |
| `finlab-analysis` | 财务分析实训（S8a/S8a-2）：财务报表比率分析（四大类 15 比率）+ 确定性逐比率判分 + 账上取数预填 | analysis 公开接口 + DTO | 外围域；S8a 仅依赖 common，S8a-2 账上取数 +accounting-api（只读 ReportingService） |
| `finlab-bootstrap` | ★唯一可执行(Spring Boot)：组装全部、Spring 注入 core 实现、Flyway、配置、ArchUnit 测试 | —（不被任何模块依赖） | 不写业务逻辑 |

---

## 2. 后端依赖方向（DAG，单向，禁环）

```
                 finlab-common ◀──────────────（所有模块都可依赖 common）
                      ▲
        ┌─────────────┼───────────────────────────────┐
        │             │                                │
 accounting-api ◀─ accounting-core            iam      │
        ▲  ▲  ▲                                        │
        │  │  └──────────── grading ◀───────┐          │
        │  └───── tax                       │          │
        └──────── training ──▶ grading      │          │
                     ▲                       │          │
                  teaching ──▶ training, grading        │
                                                        │
 finlab-bootstrap ──▶ 依赖以上全部（仅它能引用 *-core 实现）
```

**编译期依赖边（compile scope）**
- `accounting-api → common`
- `accounting-core → accounting-api, common`
- `iam → common`
- `grading → accounting-api, common`
- `tax → accounting-api, common`
- `training → accounting-api, grading, common`
- `teaching → training, grading, common`
- `analysis → common, accounting-api`（S8a 仅 common；**S8a-2 账上取数加 accounting-api** 只读 ReportingService；外围域 analysis_is_outermost）
- `bootstrap → 全部`

---

## 3. 后端强制规则（ArchUnit 校验项）

1. **无环**：模块间依赖图必须是 DAG。
2. **契约优先**：除 `bootstrap` 外，**任何模块不得依赖 `accounting-core`**；调用核算只能通过 `accounting-api`。
3. **核心不外溢**：`accounting-api` / `accounting-core` **不得依赖** tax/training/grading/teaching/iam（核算引擎不认识外围域）。
4. **common 纯净**：`finlab-common` 不得依赖任何业务模块。
5. **包级访问**：跨模块只能 import 对方 `..api..` 包；禁止 import `..core..` / `..domain..` / `..internal..`。
6. **通信方式**：跨域同步调用走 `*-api` 接口；解耦场景用 `accounting-api` 暴露的领域事件（如记账完成 → 通知判分/报表）。
7. **可执行唯一**：只有 `bootstrap` 含 `@SpringBootApplication` 与 main。

---

## 4. 前端模块边界

**两根轴**：`portals/<端>`（前端独有的呈现层）+ `modules/<域>`（与后端域同名）。

| 层 | 可以 import | 禁止 import |
|---|---|---|
| `portals/{student,teacher,admin}` | `modules/*`(经 index.ts)、`shared/*`、`stores`、`app` | 他 portal 的内部文件 |
| `modules/<域>` | `shared/*`、`stores`、**其它 modules 仅经其 index.ts** | **任何 portals/***、他域内部文件 |
| `shared/*` | 仅 `shared` 内部、第三方 | `modules/*`、`portals/*`、`stores` |
| `stores`（全局会话） | `shared`、`packages/api-client` | `portals/*`、`modules/*` |

**规则**
1. 整页（路由可达）放 `portals`；领域逻辑/特性组件放 `modules`，整页 import 域组件拼装。
2. 域模块只经 `index.ts` 对外，**不反向依赖 portal**。
3. 域名与后端一致：`web/modules/accounting` ↔ `finlab-accounting-*`。
4. 学生端 `portals/student/workspace` 是组合 accounting/tax/training 组件的"应用内应用"，本身不放领域计算逻辑。

---

## 5. 切片 × 模块影响矩阵（grill-me 输出"模块影响清单"参照）

| 切片 | 后端模块 | 前端 |
|---|---|---|
| S0 地基 | common, iam, bootstrap | app, shared, stores, portals(壳) |
| S1 核算引擎 | accounting-api, accounting-core, common | modules/accounting |
| S2 实训闭环 MVP | training, grading, accounting-api | portals/student(workspace), modules/training,grading |
| S3 凭证录入界面 | accounting-api | modules/accounting, shared/ui(F7/平衡条) |
| S4 教师端 | teaching, grading | portals/teacher, modules/teaching,grading |
| S5 出纳实训 | accounting-core(日记账/对账) | modules/accounting |
| S6 成本核算 | accounting-core | modules/accounting |
| S7 纳税申报 | tax, accounting-api | modules/tax, portals/student(workspace) |
| S8 财务分析+综合案例 | **analysis**(S8a,仅 common)；S8a-2 起 +accounting-api；**S8b 编排器 bootstrap `com.finlab.capstone`**(调 teaching/grading/tax/analysis/accounting-api 公开接口合成综合成绩,承 ADR-022；S8b-2 放宽 tax/analysis outermost 加 capstone 例外；S8b-3 教师出题挂 /api/teaching/capstone-authoring) | modules/analysis, portals/student(workspace)；S8b modules/capstone, portals/student(CapstoneWorkspace)+portals/teacher(TeacherCapstoneCases) |
| S9 电算化仿真+交付 | bootstrap(部署/导出) | portals/*, shared |

---

## 6. 维护规则

- 新增模块 / 改依赖方向 → 先改本文件 + 补 ADR（decisions-log.md），再改 `pom.xml` 与 ArchUnit 规则。
- 切片复核 10 问第 1、3、4 条以本文件为判据。
