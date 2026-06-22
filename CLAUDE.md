# CLAUDE.md — 垂直切片开发法执行指令（财务综合实训平台）

> 本文件由 Claude Code 每次启动自动加载。所有规则立即生效，无需用户重复说明。
> 注：本文件原为跨项目共享方法论模板（硬链接 + 只读）。2026-06-15 已断开硬链接，成为「财务综合实训平台」专属可写副本，母版未受影响。

---

## 0. 首次使用：安装 ai-coding-ok（做过跳过）

检查是否已安装：
```bash
test -f AGENTS.md && test -d .github/agent/memory && echo "已安装" || echo "未安装"
```

**未安装则立即执行**（不装不写任何业务代码）：
```bash
git clone https://github.com/Mark7766/ai-coding-ok ~/.claude/skills/ai-coding-ok
```
然后在会话里输入 `/ai-coding-ok`，按提示一句话描述项目，Claude 自动完成配置。

验证：
```bash
bash ~/.claude/skills/ai-coding-ok/scripts/verify.sh
# 退出码 0 = OK
```

---

## 1. 项目信息（首次使用时填写，之后保持）

```
项目名称：财务综合实训平台
客户：职业院校财会专业（需求确认与签字人 = 学院教务/专业带头人 + 任课教师）
技术栈：Vue 3 + Vite + TypeScript / Spring Boot 3 + MyBatis-Plus（Java 17）+ MySQL 8 + Redis；迁移 Flyway；测试 JUnit 5 + Testcontainers
仓库根：d:\pythone-script\anhui（monorepo 已搭；旧 demo 已归档至 _reference/ 并 .gitignore；git 已初始化并按切片入库）
当前进行中的切片：S0-S4 已完成（S4 已补 grill-me 立项 + §7 复核，转正 ✅，verify.sh 绿）；S5 出纳实训进行中（另一会话，停在 HTML demo 步，见 docs/PRD/S5-cashier/）
```

定位一句话：**用友/金蝶的业务内核 + 网中网的教学组织与自动判分**。对标网中网完整版，面向真实多人教学、全科目综合实训。参考设计文档见第 12 节末。

---

## 2. 每次会话开始必读（强制，不可跳）

按顺序读取以下文件，读完再开始任何工作：

1. `AGENTS.md` — 架构速查
2. `docs/ubiquitous-language.md` — 业务术语，命名必须严格遵守（含 会计/实训领域词，见第 8 节红线）
3. `docs/module-map.md` — 模块边界，禁止跨边界 import
4. `.github/agent/memory/project-memory.md` — 长期约束
5. `.github/agent/memory/decisions-log.md` — 历史技术决策
6. `.github/agent/memory/task-history.md` — 近期任务上下文
7. `docs/PRD/<当前切片>/spec.md` — 当前任务（若有）
8. `docs/PRD/<当前切片>/customer-signoff.md` — 客户确认底稿（存在则读）

读完后输出一行确认：`✅ 上下文已加载：[项目名] / 当前切片：[切片名]`

---

## 3. PDCA 工作节奏（每条任务都跑一遍）

```
Plan  ▶ 读上述文件，理解约束，写出执行计划
Do    ▶ 写代码 + 同步写测试（TDD：先红后绿）
Check ▶ pnpm test && mvn test && playwright test，全绿才算完
Act   ▶ 更新 task-history.md；架构变了更新 decisions-log.md；事实变了更新 project-memory.md
```

**每条任务结束必须执行 Act，不可跳过。**

---

## 4. 每条切片的 12 步流程

| 步 | 动作 | 产出物 | 质量门 |
|----|------|--------|--------|
| 0 | 仓库初始化（一次性） | 骨架 + ai-coding-ok | verify.sh 退出码 0 |
| 1 | grill-me 审讯 | spec.md + 模块影响清单 + HTML 焦点清单 | PRD 无空白假设 |
| 2 | 单页 HTML demo | customer-demos/<切片>-v<日期>.html | 顶部黄色横幅 + DEMO_ 前缀 |
| 3 | 客户确认签字 | customer-signoff.md（线下完成） | 提示用户，Claude 继续执行 |
| 4 | Vue 反推原型 | apps/web/ 可运行 + Vitest | 视觉 1:1 对齐 HTML demo |
| 5 | OpenAPI 契约 | docs/openapi.yaml + ADR | 字段严格用通用语言 |
| 6 | 数据库建模 | DDL + Flyway Migration | tenantId(校) + account_set_id(账套) + 审计字段 + version(乐观锁) |
| 7 | 后端 TDD 实现 | Controller + Service + JUnit 全绿 | 白盒/灰盒分级（见第 6 节） |
| 8 | 类型同步 | packages/api-client/ SDK | 编译期无报错 |
| 9 | 联调（关 Mock） | VITE_USE_MSW=false + 拦截器 | 拦截器约定写进 project-memory |
| 10 | E2E 回归 | Playwright 全绿 + 对比截图 | HTML demo vs Vue 对比截图附 PR |
| 11 | 系统设计 + 客户对齐复核 | 整改清单 + 记忆更新 | 第 7 节 10 问全 ✅ |
| 12 | Act（合并） | task-history + decisions-log 更新 | PR 模板复选框全勾 |

**会话中断时**：在 `docs/PRD/<切片>/workpad.md` 记录当前卡在第几步，下次会话读此文件续跑。

---

## 5. 项目目录结构

```
caiwu-training-platform/
├── CLAUDE.md  AGENTS.md                 ← 本文件 / 架构速查(ai-coding-ok 生成)
├── .github/agent/memory/               ← 三层记忆
├── package.json  pnpm-workspace.yaml   ← monorepo 根；.editorconfig .gitignore
├── apps/
│   ├── web/                            # Vue 3 + Vite + TS（三端共用单应用；portal=端，module=域）
│   │   ├── index.html  vite.config.ts  tsconfig.json  package.json  .env.{development,production}
│   │   ├── e2e/                        # Playwright（按 portal/流程组织）；Vitest 单测就近放 *.spec.ts
│   │   └── src/
│   │       ├── app/                    # 启动装配：main.ts/App.vue/全局provider + router/(根路由+登录/角色/账套守卫)
│   │       ├── portals/               # ← 按"端"分(前端独有层,后端无此概念)：各端布局/导航/整页/路由表
│   │       │   ├── student/           #   学生端：实训工作台首页 + ★workspace/(实训操作工作区:双区+步骤导航)
│   │       │   ├── teacher/           #   教师端：发布/题库/批改复核/统计 页面
│   │       │   └── admin/             #   管理端：用户/账套/课程/数据 页面
│   │       ├── modules/              # ← 按业务域分(与后端同名对齐)：可复用领域"特性单元"，不含整页
│   │       │   └── accounting/ tax/ training/ grading/ teaching/ iam/
│   │       │       └── 每域: api/ stores/ composables/ components/ types.ts index.ts(唯一出口)
│   │       ├── shared/              # 跨域基础设施
│   │       │   ├── ui/               #   金额输入(BigDecimal)/数据表格/步骤条/借贷平衡条 等无业务组件
│   │       │   ├── composables/      #   useMoney/useBalanceCheck/usePermission/useTrainingMode(练习|考核)
│   │       │   ├── directives/       #   v-permission(角色+岗位;不相容职务分离)
│   │       │   ├── utils/  styles/   #   money格式化/大写金额/date；设计令牌(混合风格:brand蓝绿 + fin仿真蓝)
│   │       │   └── types/
│   │       ├── stores/             # 全局会话态：auth/当前用户、当前账套/期间/岗位、训练模式
│   │       ├── api/                # axios实例+拦截器(JWT/错误/幂等键)；类型与请求来自 packages/api-client
│   │       └── mocks/              # MSW handlers(VITE_USE_MSW=true)，按域组织
│   └── api/                            # Spring Boot 3 + MyBatis-Plus（Java 17）—— Maven 多模块
│       ├── pom.xml                     # 父POM(packaging=pom)：统一 Spring Boot BOM/插件/Java17/依赖版本
│       ├── finlab-common/             # 公共内核(jar)：BaseEntity(tenantId+审计+version)、Money(BigDecimal)、
│       │                              #   借贷平衡/大写金额、幂等、租户/账套上下文、全局异常。不依赖任何业务模块
│       ├── finlab-accounting-api/     # ★核算引擎契约(jar)：接口+DTO+领域事件 —— 外围域只依赖它
│       ├── finlab-accounting-core/    # ★核算引擎实现(jar)：coa/voucher/posting/ledger/report/period；
│       │                              #   借贷平衡等领域逻辑写成纯Java(不依赖Spring/DB)可单测，持久化隔离在 infra 包
│       ├── finlab-iam/                # 认证/授权/岗位RBAC/账套(account_set)。依赖 common
│       ├── finlab-grading/            # 自动判分引擎(标准答案比对/计分)。依赖 accounting-api + common
│       ├── finlab-tax/                # 纳税申报计税(增/所/个)。依赖 accounting-api + common
│       ├── finlab-training/           # 实训任务/案例库/账套实例/作答提交。依赖 accounting-api + grading + common
│       ├── finlab-teaching/           # 教师端：发布/题库/进度/复核改分/统计。依赖 training + grading + common
│       └── finlab-bootstrap/          # ★唯一可执行(Spring Boot)模块：组装全部、打 fat jar
│           ├── src/main/resources/    #   application.yml + application-{dev,prod}.yml
│           │   └── db/migration/      #   Flyway 集中放这里(V1__init.sql ...)
│           └── src/test/.../ArchitectureTest.java  # ArchUnit：校验依赖方向 & 只准引用他域 *-api 包

├── packages/api-client/               # openapi-typescript 生成的 TS SDK（web 依赖，勿手改）
├── docs/
│   ├── openapi.yaml  ubiquitous-language.md  module-map.md
│   ├── customer-demos/                 # 客户确认 HTML
│   └── PRD/<切片>/{spec.md, workpad.md(中断续跑), customer-signoff.md}
├── deploy/                             # docker-compose.yml(mysql+redis+api+web) / Dockerfile.* / nginx/
└── scripts/                           # verify.sh / gen-api-client.sh / db-reset.sh
```

**目录可维护性原则（强制）**
1. **前后端按域同构对齐**：`web/src/modules/accounting` ↔ 后端 `finlab-accounting-*`，改一个功能两边在同名处。
2. **后端 Maven 多模块、一域一模块**：依赖方向由 Maven **物理强制**——核心模块 classpath 里没有外围模块，反向依赖编译不过；只有 `finlab-bootstrap` 是可执行 Spring Boot 模块，其余皆 jar。
3. **核心双重保护**：核算引擎拆 `accounting-api`(契约) + `accounting-core`(实现)，外围域只依赖 `-api`；包级访问由 bootstrap 里的 **ArchUnit 测试**强制（只准引用他域 `*-api` 包，禁碰 core/domain/internal）。依赖只能从外围域单向指向核算引擎，`accounting-*` 不得依赖 training/grading/tax。
4. **领域纯净**：`accounting-core` 的借贷平衡/结转等领域逻辑用不依赖 Spring/DB 的纯 Java，便于单测；持久化适配隔离在 `infra` 包。
5. **横切只进 `finlab-common`**：BaseEntity、Money、借贷平衡、大写金额、幂等、租户/账套上下文——第 8 节红线靠它落地，业务模块不得各写一份。
6. **生成物不手改**：`packages/api-client` 由 openapi 生成；DB 变更只走 `bootstrap/.../db/migration` 的 Flyway 脚本。
7. **前端 portal 与 module 分工**：`portals/<端>` 放路由可达的整页 + 该端布局/导航（"哪个端、长什么样"）；`modules/<域>` 放可复用领域逻辑与特性组件（"业务怎么算、怎么取数"）。整页 import 域组件拼装，**域模块只通过 index.ts 对外、绝不反向依赖 portal**；domain module 仍与后端同名对齐，portal 是前端独有呈现层。学生端 `workspace/` 是组合 accounting/tax/training 组件的"应用内应用"。

---

## 6. 白盒 / 灰盒 / 黑盒分级（已适配财务实训领域）

| 模块类型 | 级别 | Claude 的工作 |
|----------|------|---------------|
| 会计核算引擎（凭证借贷平衡 / 记账过账 / 期末结转结账 / 账簿报表汇总） | 白盒 | 逐行解释，逐行审 |
| 自动判分引擎（标准答案比对 / 计分规则 / 错误定位） | 白盒 | 逐行解释，逐行审 |
| 账套数据隔离 / 认证授权 / 岗位 RBAC（不相容职务分离） | 白盒 | 逐行解释，逐行审 |
| 纳税申报计税（增值税 / 企业所得税 / 个税） | 白盒 | 逐行解释，逐行审 |
| 操作留痕 / 变更追溯（审计日志） | 灰盒 | 审接口契约 + 测试结果 |
| 账簿查询 / 报表展示 / 教学仪表盘 UI | 灰盒 | 看截图 + 关键交互测试 |
| 工具函数（大写金额 / 日期 / 纯计算，无状态） | 黑盒 | 看测试覆盖率 |

---

## 7. 切片完成复核（合并前必跑，10 问）

```
【系统设计】
1. docs/module-map.md 需要更新吗？
2. docs/ubiquitous-language.md 有遗漏新术语吗？
3. 是否引入了浅层模块（接口多、内部暴露）？
4. 是否有跨模块内部 import？
5. project-memory.md 需要追加新约束吗？
6. decisions-log.md 需要补 ADR 吗？

【客户对齐】
7. Vue 实现视觉/交互是否与 HTML demo 一致？
8. customer-signoff.md「锁定项」是否全部遵守（若已有）？
9. 开放问题是否全部已实现？
10. 是否出现了客户没确认过的新视觉/交互？

输出整改清单，用户批准后才合并。
```

---

## 8. 质量红线（违反任意一条立即停下）

- 所有数据表必须有 `tenantId`（语义=学校/机构）字段；学生业务数据再按 `account_set_id`（账套）隔离，杜绝跨账套读写
- 所有写操作支持 `Idempotency-Key`；**记账 / 期末结账 / 提交判分必须幂等**，防重复过账与重复计分
- 所有业务表含 `created_at/by`、`updated_at/by`、`deleted_at`（软删除）+ `version`（乐观锁）
- 涉及钱 / 权限 / 判分的代码必须白盒审 + 逐行解释
- 金额一律用 `BigDecimal`（统一 `Money` 类型 + 规定小数位与舍入策略），**严禁 float/double 参与金额计算**
- **记账前强制校验借贷平衡**（借方合计＝贷方合计），不平衡拒绝过账
- 账套任意时点满足 `资产＝负债＋所有者权益` 与试算平衡；CI 用脚本批量验证多笔流转后差额恒为 0
- 已记账凭证不可直接修改，只能反记账 / 红字冲销（保留教学考点与可追溯）
- OpenAPI 字段名严格用 `ubiquitous-language.md` 中的英文标准词
- PRD 必须明确写「不做的事」
- 禁止 `git push --force` 到 main
- 禁止直接 `gh pr merge`（走 land 流程或人工按钮）

---

## 9. 标准提示词（直接使用）

### P0 · grill-me 审讯
```
/grill-me
新切片：[一句话功能描述]
客户：职业院校财会专业（[学院/班级规模]）

扮演挑剔产品经理审讯我，规则：
1. 一次只问一个问题，等我答再问下一个
2. 深入失败/异常/并发/越权情况
3. 教学场景必问：判分标准谁定？标准答案怎么维护？整班并发规模？练习/考核双模式差异？防作弊？
4. 平台通用必问：账套隔离 / 岗位权限分级 / 操作留痕 / 幂等性（防重复记账）/ 软删除
5. 必问：客户最关心的视觉优先级？决策人和签字流程？哪些演示够用哪些必须跑通？
6. 问完后整理成 docs/PRD/[切片名]/spec.md
7. 同时输出：模块影响清单 + HTML demo 焦点清单
```

### P1 · HTML demo 生成
```
为切片 [切片名] 生成客户确认 HTML demo。
PRD：docs/PRD/[切片名]/spec.md
通用语言：docs/ubiquitous-language.md
焦点清单：[grill-me 输出的焦点清单]
设计参考：财务实训平台_界面设计文档.html（混合风格：外层教学壳 + 仿真财务软件里子）

要求：
- 单文件，内联 CSS/JS，仅允许 CDN
- 输出到 docs/customer-demos/[切片名]-v[YYYYMMDD].html
- 顶部黄色横幅：「客户确认 demo · v[日期] · 仅供需求确认，非生产代码」
- 所有数据用 JS 假数据，变量名带 DEMO_ 前缀
- 末尾 <details>：① 已演示功能 ② 待客户确认的开放问题

生成后提示：请将此 HTML 发给客户确认，线下签字后填写 customer-signoff.md。
```

### P2 · Vue 反推原型
```
把客户已确认的 HTML demo 反推为 Vue 3 切片。

输入：
- docs/customer-demos/[切片名]-v[日期].html
- docs/PRD/[切片名]/spec.md
- docs/ubiquitous-language.md
- docs/PRD/[切片名]/customer-signoff.md（存在则读取锁定项）

约束：
- 视觉与布局 1:1 对齐 HTML demo
- 目录：src/portals/<端>（整页+布局+路由；student 端含 workspace 实训工作区）+ src/modules/<域>/{api,stores,composables,components,types.ts,index.ts}（领域特性单元，与后端同名）+ src/shared(ui/composables/directives/utils/styles) + src/stores(全局会话) + src/api(client) + src/app(装配+守卫)
- 规则：整页放 portal、领域逻辑放 module；module 只通过 index.ts 对外、不反向依赖 portal；禁止跨域 import 他域内部文件
- 接口走各域 api（底层用 packages/api-client SDK），开发期 MSW mock（VITE_USE_MSW=true）
- TDD：Vitest 单测先红后绿
- 每个 view 顶部注释：// 对应客户确认 demo: <html 文件名>
```

### P3 · OpenAPI 契约
```
基于 Vue 原型 + docs/ubiquitous-language.md + docs/customer-demos/[切片名]-v[日期].html
生成 OpenAPI 3.1 YAML：

- schema 字段名严格用通用语言英文标准词
- 错误码：{ code: "VOUCHER_UNBALANCED" / "TENANT_QUOTA_EXCEEDED", message, details }
- 所有写操作传 Idempotency-Key
- 所有资源含 tenantId；学生业务资源含 accountSetId
- 分页：?page=&pageSize=&sort=
- 输出到 docs/openapi.yaml
- 写一条 ADR 进 decisions-log.md
```

### P4 · 后端 TDD 实现（Spring Boot + Java）
```
按 docs/openapi.yaml 实现 [模块名] Controller + Service。
审查级别（见 module-map.md）：[白盒 / 灰盒]

TDD 节奏：
1. 写最简正常路径 JUnit 5 测试 → 跑红
2. 最少实现让它绿
3. 重构（保持绿）
4. 加边界测试 → 重复

- 数据访问用 MyBatis-Plus；DB 集成测试用 Testcontainers(MySQL)
- 白盒模块（核算引擎/判分/计税/账套隔离）：每段解释做了什么、为什么
- 每步把 mvn test 完整输出给我，不许跳
- 复杂业务规则（借贷平衡/结转/计税口径/判分权重）写进 project-memory.md
```

### P5 · E2E 回归
```
启动 dev server。
用 Playwright MCP 走完整流程：[列主要步骤]
每步截图，console 报错全报。
最后输出 HTML demo vs Vue 实现并排对比截图，附到 PR 描述。
```

---

## 10. 模型分工

| 任务 | 模型 |
|------|------|
| grill-me / HTML demo / Vue 反推 / 架构分析 | Claude Opus 4.7 |
| 后端 TDD / 类型同步 / 联调 | Claude Sonnet 4.6 |
| Playwright E2E / UI 走查 | Claude Sonnet 4.6 + Playwright MCP |
| 行内补全 / MyBatis 映射 / 空值守卫 | GitHub Copilot |

---

## 11. 启动指令（新会话开始时 Claude 自动执行）

1. 执行第 2 节「每次会话开始必读」，加载所有上下文
2. 读 `docs/PRD/` 目录，找到当前非 Done 切片（按 workpad.md 判断进度）
3. 若有中断的切片，从 workpad.md 记录的步骤续跑
4. 若无进行中切片，提示用户：「所有切片已完成，是否开始新切片？」
5. 每步完成在 workpad.md 写 ✅，遇到真正阻塞（缺权限/工具/凭据）说明：缺什么、为什么阻塞、人需要做什么来解锁

---

## 12. 项目切片清单（Backlog · 财务综合实训平台）

> 切片 = 一条端到端可演示的薄功能，逐条跑第 4 节 12 步流程。状态：⬜未开始 / 🔵进行中 / ✅完成。
> 阶段对应《财务实训平台_建设方案.html》的四阶段路线图。

| 切片 | 名称 | 范围 | 主白盒点 | 阶段 | 状态 |
|------|------|------|----------|------|------|
| S0 | 仓库初始化与地基 | 骨架 + ai-coding-ok + 三端登录 + 账套/RBAC 基础 | 认证授权/账套隔离 | 一 | ✅ 骨架+ai-coding-ok+真JWT登录+路径式RBAC+不相容职务分离 全绿 |
| S1 | 会计核算引擎地基 | COA 科目表 + 凭证 + 借贷平衡 + 记账过账 + 账簿 + 试算平衡 + 三大报表 | 核算引擎 | 一 | ✅ 后端完整(建账→记账→账簿→期末→三表+辅助+现金流量)，Testcontainers 真 MySQL 验证 |
| S2 | 实训闭环 MVP | 一道工业题端到端：建账→填凭证→记账→出报表→**自动判分** | 判分引擎 | 二 | ✅ 判分引擎+提交闭环+教师复核改分+错题本，前后端+E2E 全绿 |
| S3 | 凭证录入操作界面 | 双区布局 + 步骤导航 + F7 科目参照 + 借贷实时校验 + 练习/考核双模式 | — | 二 | ✅ 工作区(任务条+步骤+双区+仿真凭证+F7键盘+大写+双模式) E2E 绿 |
| S4 | 教师端 | 任务发布 + 题库/案例库 + 进度看板 + 人工复核改分 + 成绩统计 | — | 三 | ✅ 五项子功能齐 + finlab-teaching+V10+IT + E2E 4/4 + ArchUnit 6/6 + grill-me 立项(Q1-Q6 拍板:题库全员共享)/ADR-006/§7 复核 全过 |
| S5 | 出纳实训 | 现金/银行日记账 + 银行对账 + 余额调节表 | 核算引擎 | 三 | ⬜ |
| S6 | 成本核算实训 | 费用归集分配 + 生产成本结转 + 产品成本计算 | 核算引擎 | 三 | ✅ 品种/分批/分步三法 + 多分配标准(5)+多完工在产法(4)+辅助四法(代数高斯消元)+数据源双轨(手工/账上取数)+教师出题(引擎算标答)；6 族 E2E 全绿/ArchUnit 8/8。平行结转法/定额比例法留后续 |
| S7 | 纳税申报实训 | 增值税/所得税/个税 算税→申报表→缴款→完税 操作闭环 | 计税 | 三 | ✅ ADR-017；长肉 finlab-tax(外围域)。S7a 增值税(一般+小规模)/S7c 企业所得税/S7d 个税(七级累进)/S7e 附加税费(计提+缴款) 四税目全闭环+S7f CIT 账上取数(双轨)；纯 Java 引擎双用算标答+判分隔离连环错(AI 不计分)，缴款走凭证引擎挂 C06。tax 单测33+真库IT5+E2E6。**边界**：VAT 销项/进项账上取数需扩 COA 子科目留专项；优惠/预缴/AI 诊断超纲 |
| S8 | 财务分析 + 分行业综合案例 | 财务比率/报表分析 + 工业/商业/服务业整月业务包 | — | 三 | ⬜ |
| S9 | 电算化仿真 + 交付打磨 | 仿用友/金蝶界面 + 报表导出 + 整班并发压测 + 防作弊 + 部署上线 | — | 四 | ⬜ |

**可复用资产（迁移升级，非从零）**
- 核算引擎逻辑 ← `_reference/汽车离合器AI-MES系统.html`（双分录 + 强制借贷平衡 + 报表实时汇总）→ S1
- 纳税申报闭环 + 操作留痕 ← `_reference/AI财税大脑_通用版_数据可导入.html` → S7
- 教学组织 / 待批改回写 / 成绩重算 ← `_reference/金融大数据Python实训平台.html` → S2/S4
- 岗位 RBAC / 权限拦截留痕 ← `_reference/AI财税大脑...`（allowed()/拦截）→ S0

**已产出设计文档（作为早期切片的 HTML demo 与签字底稿基础）**
- `docs/design/财务实训平台_建设方案.html` — 总体架构 + 技术选型 + 数据模型 + 路线图
- `docs/design/财务实训平台_界面设计文档.html` — 学生端全流程操作界面与交互规范（混合风格）

> 注：上表为初版四阶段路线图，S5/S8/S9 等的「✅完成」实况以 `.github/agent/memory/project-memory.md`「当前阶段」为准（表未逐切片回填）。S10 助教 / S11 教学组织闭环为后增 epic，亦见记忆。

## 12.1 留白功能排期（Backlog · 优先级 · 2026-06-18 立项）

> S0–S11 主体已闭环（详见 project-memory）。以下为剩余「留白」功能，**按优先级 backlog 排序、不绑定日期**，逐条走第 4 节 12 步流程。完整明细见 **`docs/PRD/_backlog/roadmap-deferred.md`**。
> 排序依据：S6h/S7g 无外部依赖先行；国产 LLM key 已具备 → S10-D 解锁；S5b 依赖 S10-D。

| 序 | 切片 | 名称 | 白盒点 | 外部依赖 | 预估 | 状态 |
|----|------|------|--------|----------|------|------|
| P1 | S6h | 成本结转两法（平行结转法 + 定额比例法） | 核算引擎 | 无 | ~2–3d | ✅ 全栈闭环落库（V33+服务+控制器+前端两法 UI；CostAccountingIT 真库 8/8；E2E 待隔离实跑）TASK-063 |
| P2 | S7g | VAT 销项/进项账上取数（扩 COA 子科目，**用 V34**，V33 已被 S6h 占） | 计税 | 无 | ~3–4d | ⬜ |
| P3 | S10-D | 真 LLM（国产）key 联调 + SSE 真流 + E2E | —(旁路) | 国产 key ✅ | ~1–2d | ⬜ |
| P4 | S5b | 出纳银行对账 AI 诊断（消费 S10，不计分） | —(AI 不计分) | 依赖 S10-D | ~2–3d | ⬜ |

**收尾杂项**（非切片）：grading-closure/standard-echo E2E 去硬编码 8888；CashierWorkspace 3 处 TS6133（归 S11 前端 WIP 会话）。
**明确不做**：VAT 优惠/预缴、服务业综合案例 COA、AI 向量 RAG（二期）。
