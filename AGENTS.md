<!-- ai-coding-ok: v3.1.0 -->
# AGENTS.md — 财务综合实训平台

> 架构速查（每次会话第一读）。完整方法论与切片流程见根目录 `CLAUDE.md`；本文件只给"地图"。
> 三层记忆在 `.github/agent/memory/`。Plan 阶段先读，Act 阶段回写（见 `CLAUDE.md` §3 PDCA）。

## 项目概述

**财务综合实训平台** —— 职业院校财会专业的多人在线综合实训系统。定位：**用友/金蝶的业务内核 + 网中网的教学组织与自动判分**。学生在隔离账套里走"建账→记账→报表→纳税"全流程，系统自动判分，教师发布任务并复核改分。

## 系统架构与数据流

```
浏览器(Vue3/TS, 三端 portal)
   │  /api 代理
   ▼
finlab-bootstrap (唯一可执行 Spring Boot, 8888)  ── Flyway ──▶ MySQL 8
   │  组装全部域模块
   ├─ finlab-accounting-api(契约)  ◀── 外围域只依赖它
   ├─ finlab-accounting-core(核算引擎实现: coa/voucher/posting/ledger/report/period)
   ├─ finlab-grading(自动判分: 期末余额结果比对 + 人工复核改分)
   ├─ finlab-training(实训任务/作答/提交判分编排) ──依赖──▶ grading + accounting-api
   ├─ finlab-tax / finlab-teaching / finlab-iam
   └─ finlab-common(BaseEntity/Money/借贷平衡/租户账套上下文/异常)  ◀── 横切只进这里
```

依赖方向由 **Maven 物理强制**（核心 classpath 无外围模块）+ **ArchUnit 测试**守包级边界（只准引他域 `*-api`，禁碰 core/internal；accounting 不得依赖 tax/training/grading）。

- **`apps/api/`** — Spring Boot 3 + MyBatis-Plus（Java 17）Maven 多模块；DB 迁移集中在 `finlab-bootstrap/src/main/resources/db/migration`（V1…V8）。
- **`apps/web/`** — Vue 3 + Vite + TS。`portals/{student,teacher,admin}`=路由可达整页+布局；`modules/<域>`=与后端同名的领域单元（api/stores/components，唯一出口 index.ts）；`shared/` 基础设施；`stores/session.ts` 全局会话（user/账套/taskId/期间/岗位）。
- **`packages/api-client/`** — openapi-typescript 从 `docs/openapi.yaml` 生成的 TS SDK（**勿手改**）。
- **`docs/`** — openapi.yaml / ubiquitous-language.md / module-map.md / PRD/<切片>/ / design/。

## 常用命令

```bash
# 后端（在 apps/api 下）
mvn -f apps/api/pom.xml test                 # 单测 + ArchUnit（无需 Docker，快速门）
mvn -pl finlab-bootstrap -am verify \
    -Dspring-boot.repackage.skip=true        # 集成测试（Testcontainers, 需 Docker）
mvn -pl finlab-bootstrap -am package -DskipTests   # 打可执行 fat jar（先停占用 jar 的进程）

# 前端（在 apps/web 下，pnpm）
pnpm --filter @finlab/web dev                # 开发服(5173, 代理 /api→8888)
pnpm --filter @finlab/web build              # vue-tsc 类型检查 + vite build
pnpm --filter @finlab/api-client generate    # 由 docs/openapi.yaml 重生成 SDK
pnpm --filter @finlab/web e2e                # Playwright E2E（用本机 Edge channel）

# 整仓自检（退出码 0 = OK）
bash scripts/verify.sh                        # 结构 + 后端 mvn test + 前端 typecheck
```

**契约改动闭环**：改了 Controller/DTO → 跑 `OpenApiExportIT`(Testcontainers 导出 `docs/openapi.yaml`) → `pnpm --filter @finlab/api-client generate` 重生成 SDK，否则前端类型缺字段/路径。

## 约定与模式（本项目）

- **金额一律 `Money`(BigDecimal, 2 位, HALF_UP)**，严禁 float/double 参与金额计算。
- **记账前强制校验借贷平衡**，不平拒绝过账（`VOUCHER_UNBALANCED`）；已记账凭证不可改，只能反记账/红冲。
- **多租户 + 账套隔离**：业务表带 `tenantId`(学校)，学生业务数据再按 `accountSetId` 隔离。
- **审计字段**：`created_at/by`、`updated_at/by`、`deleted_at`(软删) + `version`(乐观锁 @Version)。
- **幂等**：记账/期末结账/提交判分必须幂等（防重复过账与重复计分）。
- **领域纯净**：核算/判分领域逻辑写成不依赖 Spring/DB 的纯 Java（可单测），持久化隔离在 `infra` 包。
- **前后端按域同构**：`web/src/modules/accounting` ↔ 后端 `finlab-accounting-*`。
- OpenAPI 字段名严格用 `docs/ubiquitous-language.md` 英文标准词。

## 当前进度（详见 CLAUDE.md §12 切片清单）

| 切片 | 范围 | 状态 |
|------|------|------|
| S0 | 仓库骨架 + 真 JWT 登录 + 账套/RBAC + 不相容职务分离 | ✅ 认证授权完整（iam + bootstrap security） |
| S1 | 会计核算引擎（建账→记账→账簿→期末→三表+辅助+现金流量） | ✅ 后端完整，真 MySQL 验证 |
| S2 | 实训闭环 MVP：建账→记账→**自动判分**+教师复核改分 | ✅ 后端+前端+E2E 闭环全绿 |
| S3 | 凭证录入操作界面（仿真工作区：双区+步骤+F7+借贷校验+大写+双模式） | ✅ 前端 + E2E 绿 |
| S4+ | 教师端深化 / 出纳 / 成本 / 纳税 / 分析 / 交付 | ⬜ |

测试矩阵：后端单测 17（accounting 8 + grading 4 + iam 5）+ IT 23（+AuthApiIT 5）+ 前端 Playwright E2E 3，`verify.sh` exit 0。

**认证**：所有 `/api/**`（除 `/api/auth/**` 与文档）须带 `Authorization: Bearer <JWT>`；登录 `POST /api/auth/login`（种子账号 student/teacher/admin，口令 finlab123）。教师专属写操作走 ROLE_TEACHER；岗位 RBAC 用前端 `v-permission`。

## 重要约束

- 禁止 `git push --force` 到 main；禁止直接 `gh pr merge`（走 land / 人工按钮）。
- DB 变更只走 Flyway 脚本（`bootstrap/.../db/migration`）；`packages/api-client` 是生成物勿手改。
- 本机环境坑：后端端口用 **8888**（Windows 保留 8080/8090）；Testcontainers 需固定 docker `api.version=1.43`；运行中的后端会锁 finlab.jar，重打包前先停进程。
