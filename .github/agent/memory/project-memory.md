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
| 当前阶段 | S0✅/S1✅/S2✅/S3✅/**S4✅（教师端，已补 grill-me 立项 Q1-Q6 拍板转正）**；S0-S4 已入库。并发：S5 出纳(另会话,HTML demo 步)、S10 BizClaw 智能助教(另会话,grill-me 立项/ADR-007-008) 进行中 |
| 主语言 | Java 17（后端）/ TypeScript（前端） |
| 后端框架 | Spring Boot 3.2.5 + MyBatis-Plus 3.5.7（Maven 多模块） |
| 前端框架 | Vue 3 + Vite + Element Plus + Pinia + vue-router |
| 数据库 | MySQL 8 + Flyway（V1…V10）；规划 Redis |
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
- **依赖方向双重保护**：Maven 物理强制（核心 classpath 无外围）+ bootstrap 里 ArchUnit **6 条规则**（无环 / accounting.core 不外溢 / 核心不认外围 / common 纯净 / **training.infra 不外溢 / grading.infra 不外溢**——外围域须经公开接口，S4 teaching 复用范式）。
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
| finlab-teaching | 题库/案例库 + 案例发布为任务 + 进度看板 + 成绩统计（复用 training/grading 公开接口） | 🔵 S4（功能+IT+E2E 绿，未立项验收） |
| finlab-tax | 纳税申报计税（增/所/个） | ⬜ stub |
| finlab-iam | 认证(JWT/BCrypt) + 路径式 RBAC + 不相容职务分离(白盒) + DemoUserSeeder | ✅ S0 |
| apps/web 三端 | student(工作区+成绩+错题本) / teacher(发布+标准答案+看板改分) / admin(账套/模板) | ✅ S1/S2 部分 |

---

## ⚠️ 关键约束（红线，违反即停）

1. **金额一律 `Money`（BigDecimal, 2 位, HALF_UP）**，严禁 float/double 参与金额计算（判分分数也用 BigDecimal）。
2. **记账前强制校验借贷平衡**，不平拒绝（`VOUCHER_UNBALANCED`）；账套任意时点满足 资产=负债+所有者权益、试算平衡。
3. **已记账凭证不可直接改**，只能反记账/红字冲销（保留教学考点与可追溯）。
4. **多租户 + 账套隔离**：业务表带 `tenantId`(学校)，学生数据再按 `accountSetId` 隔离，杜绝跨账套读写。
5. **审计 + 乐观锁**：`created/updated_at/by`、`deleted_at`(软删)、`version`(@Version)。
6. **幂等**：记账/期末结账/提交判分必须幂等（防重复过账与重复计分）。
7. OpenAPI 字段名严格用 `docs/ubiquitous-language.md` 英文标准词；PRD 必须写"不做的事"。
8. 禁止 `git push --force` 到 main；禁止直接 `gh pr merge`。DB 只走 Flyway；`packages/api-client` 勿手改。
9. **认证授权**：所有 `/api/**`（除 `/api/auth/**` 与文档）须带 Bearer JWT；口令 BCrypt 存储严禁明文；不相容职务分离（出纳↔记账/审核/主管、制单↔审核、记账↔审核）分配岗位前必校验。JWT 密钥/Demo 口令生产用环境变量覆盖。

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
