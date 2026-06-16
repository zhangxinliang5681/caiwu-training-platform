# 📜 财务综合实训平台 — 任务历史

> 近期任务摘要，给 AI 短期上下文。最新在上，保留最近 ~30 条。详尽过程见 `docs/PRD/<切片>/workpad.md`。

---

## 任务记录

### [TASK-011] S0-S3 收尾：按切片入库 + 文档状态同步
- **日期**：2026-06-16 ｜ **类型**：chore（收尾，无业务代码改动）
- **摘要**：S0-S3（及已完成的 S4）功能/测试/E2E 早已绿但从未入库（首提交仅 S0 骨架 68 文件，之后 39 改+197 新未提交）。按切片把工作树快照入库：`feat(S0)` 认证授权 / `feat(S1)` 核算引擎 / `feat(S2)` 判分闭环 / `feat(S3)` 凭证工作区 / `feat(S4)` 教师端(TASK-010，标注未走 grill-me 立项) / `chore(web)` 跨切片前端外壳与构建 / `docs` 收尾闭环，共 7 commit（均在 main，未 push/merge，守红线）。同步修文档脱节：CLAUDE.md §1/§12 状态(S1 🔵→✅、S2 ⬜→✅)、S1 workpad 12 步勾选口径 + 补 §7 十问复核、project-memory 当前阶段(补 S3 ✅ + 入库)。
- **变更文件**：CLAUDE.md、docs/PRD/S1-accounting-engine/workpad.md、.github/agent/memory/{project-memory,task-history}.md；git 新增 7 个切片/收尾 commit。
- **注意**：切片 commit 是对单一工作树快照的回溯归类（按模块/路径归属），非逐 commit 可独立构建；跨切片单文件(router/main/package.json 等)归入 `chore(web)`。未重跑全量构建（需 Docker/MySQL），快照即记忆所载最后绿态。会话期间 task-history/project-memory 由用户并行补录 S4，本条与之兼容未覆盖。

### [TASK-010] S4 教师端（题库/案例库 + 进度看板 + 成绩统计）
- **日期**：2026-06-16 ｜ **类型**：feat（教师端；注：未走 grill-me 正式立项验收，同 S0-S3 直接建）
- **摘要**：finlab-teaching 落地（原仅 stub）。V10 `training_case` + `case_standard_line`。TeachingService：案例 CRUD / **publishCase**（复用 TrainingService.publishTask + GradingService.setStandard 把案例标准答案复制到任务）/ taskStats（状态分布+平均/最高/最低+分数段桶）/ progress（进度看板）。**只用 training/grading 公开接口，不碰其内部表**（守 ArchUnit）。/api/teaching/** 整段 ROLE_TEACHER。前端 modules/teaching/api + TeacherCases（题库列表+新建案例含标准答案+发布）+ TeacherStats（进度看板+成绩统计分数段条形图），替换路由占位。
- **变更文件**：`finlab-teaching/**`、`V10__teaching_case.sql`、`SecurityConfig`（teaching 教师专属）、`apps/web/modules/teaching/**`、`portals/teacher/{TeacherCases,TeacherStats}.vue`、router、`packages/api-client`(regen)、`e2e/teacher-cases.spec.ts`
- **测试**：TeachingServiceIT 1（建案例→发布→学生提交→统计/进度反映）真 MySQL 绿；ArchUnit 4/4；Playwright E2E **4/4**（+教师案例发布看板）；verify.sh exit 0。
- **注意**：teaching 复用上游接口的模式可作后续域参考；已有的 TeacherTasks(发布)/TeacherGrading(改分,S2) 未动。

### [TASK-009] S3 凭证录入操作界面（仿真工作区）
- **日期**：2026-06-16 ｜ **类型**：feat（前端 UX，无后端改动）
- **摘要**：按设计文档建学生实训操作工作区：外层教学壳（任务条+模式标签+计时+步骤导航 done/cur/lock）+ 左资料区可折叠 + 右仿真操作区。核心 `VoucherEntry.vue`（财务深蓝表、凭证头、多分录+F7+实时借贷校验+大写金额，不平禁保存）；`F7Dialog.vue`（编码/名称搜索+键盘↑↓回车）；练习/考核双模式（标色+倒计时45min自动提交）；账簿报表复用 S1、提交判分复用 S2。`shared/utils/rmb.ts` 大写金额（整数分，Vitest 8 例）。
- **变更文件**：`apps/web/portals/student/workspace/{Workspace,VoucherEntry,F7Dialog}.vue`、`shared/utils/rmb.ts(+spec)`、`shared/directives` 无；路由 `/student/workspace` 替 accounting-demo（**删 AccountingDemo.vue**）；StudentHome/menus；E2E spec 改驱动工作区
- **测试**：rmb 单测 8；Playwright E2E 3/3（工作区期初激活→仿真记账→提交满分→教师改分）；verify.sh exit 0；vite build 绿。
- **注意**：E2E voucher 输入 scope 到 `.fin`（期初/凭证均有"0.00"占位，避免 nth 错位）。无后端改动故未重打 jar。

### [TASK-008] 租户/用户从 token 取（收尾 S0 越权口子）
- **日期**：2026-06-16 ｜ **类型**：refactor（安全）
- **摘要**：新增 `CurrentContext`（finlab-common ThreadLocal，横切只进 common），JwtAuthFilter 认证后 set/finally clear。删 accounting/training/grading 全部 `DEFAULT_TENANT=1L`→`CurrentContext.tenantId()`（未设回退 1，服务层 IT 仍绿）。training/grading 控制器 studentId/reviewerId 改 `CurrentContext.requireUserId()`（不再由客户端传，堵越权）；ReviewScoreRequest 去 reviewerId。前端 SDK + 调用方去参。
- **变更文件**：`finlab-common/CurrentContext.java`、`security/JwtAuthFilter.java`、`AccountingServiceImpl/AccountSetServiceImpl/AuxiliaryServiceImpl/TrainingServiceImpl`、`Training/GradingController`、`ReviewScoreRequest`、`apps/web/modules/training/api/training.ts` + 5 调用方、`packages/api-client`(regen)
- **测试**：服务层 IT 全绿（CurrentContext 默认租户 1）；AuthApiIT 5 + RestApiIT 2 + E2E 3 全绿；verify.sh exit 0。
- **注意**：服务层 IT 直调服务无 HTTP 上下文 → CurrentContext 未设 → 租户回退 1（与旧行为一致）。

### [TASK-007] S0 真认证授权（JWT + RBAC + 不相容职务分离）
- **日期**：2026-06-16 ｜ **类型**：feat（白盒：认证授权）
- **摘要**：补完 S0。finlab-iam：JwtService(HS256)/AuthService(BCrypt 登录)/UserService(assignPosts 校验职务分离)/AuthController(/api/auth/login,/me)/DemoUserSeeder(幂等建 admin/teacher/student 固定 id 口令 finlab123)；IncompatibleDuties 纯 Java 白盒(单测 5)。V9 sys_user+user_post。bootstrap SecurityConfig(无状态)+JwtAuthFilter，**路径式 RBAC**(教师专属写操作 ROLE_TEACHER，其余 /api 须认证)。前端：client.ts 中间件挂 Bearer+401 跳登录、session.login 真登录存 token、Login.vue 真表单+Demo 调真 login、v-permission 指令。
- **变更文件**：`finlab-iam/**`、`finlab-bootstrap/security/**`、`V9__iam.sql`、`application.yml`(jwt/demo-password)、`apps/web/{api/client.ts,stores/session.ts,modules/iam/**,portals/Login.vue,shared/directives/permission.ts,app/main.ts}`、`RestApiIT(@WithMockUser)`、`AuthApiIT`
- **测试**：iam 单测 IncompatibleDutiesTest 5；IT AuthApiIT 5(登录/me/401/RBAC 403/职务分离)+RestApiIT 修复；Playwright E2E 3 例改真登录全绿；verify.sh exit 0。
- **注意**：改后端 auth 须重打 fat jar 重启；token 含 userId/tenantId/role/posts，各服务 `DEFAULT_TENANT=1L` TODO 留待后续从 token 取。

### [TASK-006] S2 接入 ai-coding-ok 三层记忆 + 切片复核
- **日期**：2026-06-16 ｜ **类型**：chore/docs
- **摘要**：clone ai-coding-ok 到 `~/.claude/skills/`，copilot 模板拷入项目（**保留项目专属 CLAUDE.md 不覆盖**）；填实 AGENTS.md + project-memory + decisions-log(ADR-001~004) + task-history；S2 走切片完成 10 问复核。
- **变更文件**：`AGENTS.md`、`.github/agent/**`、`.github/agent/memory/*.md`、`.github/{copilot-instructions,project-metadata}*`、`docs/PRD/S2-grading-engine/workpad.md`
- **注意**：CLAUDE.md §2 的必读清单现已可解析（AGENTS.md + 三层记忆就位）。`.github/agent/` 下框架文件(system-prompt/coding-standards/workflows)仍是 ai-coding-ok 通用模板，按需再特化。

### [TASK-005] S2 E2E 回归（Playwright，真后端真库）
- **日期**：2026-06-16 ｜ **类型**：test
- **摘要**：重打后端 fat jar(34MB，应用 V7/V8)并 8888 启动；apps/web 接 Playwright（**Edge channel:msedge 免下载**）；`e2e/grading-closure.spec.ts` 3 例全绿：学生 UI 建账→激活→记账→提交→满分100；我的成绩100；教师看板→改分85生效。截图落 `e2e/screenshots/`。
- **变更文件**：`apps/web/playwright.config.ts`、`apps/web/e2e/grading-closure.spec.ts`、`apps/web/package.json`、`.gitignore`
- **注意**：E2E 需后端 8888 + 前端 5173 + 本机 MySQL 在跑。

### [TASK-004] S2 教师人工复核改分 + 错题本
- **日期**：2026-06-16 ｜ **类型**：feat
- **摘要**：V8 迁移 grading_result 加 reviewed_score/reviewer_id/review_comment/reviewed_at；**生效分=人工分??自动分**；GradingService.review；TrainingService.listTaskSubmissions+reviewScore(编排回写)；前端教师看板+改分抽屉、学生错题本。GradingServiceIT 加复核例（3/3 绿）。
- **变更文件**：`finlab-grading/**`、`finlab-training/**`、`apps/web/portals/teacher/TeacherGrading.vue`、`apps/web/portals/student/StudentMistakes.vue`、`V8__grading_review.sql`
- **注意**：改 DTO 后已重跑 OpenApiExportIT + 重生成 SDK。

### [TASK-003] S2 自动判分引擎 + 提交闭环 + 前端判分页
- **日期**：2026-06-16 ｜ **类型**：feat
- **摘要**：finlab-grading 域（纯 Java GradingEngine + V7 三表 + GradingService setStandard/grade/getResult，幂等）；TrainingService.submitTask 编排（置 SUBMITTED→判分→回写 GRADED）；前端学生提交判分卡 + 我的成绩页 + 教师标准答案维护页。单测 GradingEngineTest 4 + IT GradingServiceIT 2。
- **变更文件**：`finlab-grading/**`、`finlab-training/{TrainingService*,web}`、`apps/web/modules/grading/**`、`apps/web/portals/{student,teacher}/**`、`V7__grading.sql`
- **注意**：判分口径见 ADR-004。

### [TASK-002] S1 会计核算引擎（建账→记账→账簿→期末→三表+辅助+现金流量）
- **日期**：2026-06-15 ｜ **类型**：feat
- **摘要**：accounting-core 领域核心（借贷平衡/过账/试算/三表/结转）纯 Java 单测全绿；MyBatis-Plus 持久化 + AccountingServiceImpl(事务/幂等/乐观锁)；建账复制行业模板+期初+激活；报表读侧；期末结转结账；辅助核算(V4)；现金流量表(V5)；REST+OpenAPI+前端 SDK。Testcontainers 真 MySQL IT 全绿。
- **变更文件**：`finlab-accounting-{api,core}/**`、`V2..V5`、`docs/openapi.yaml`、`packages/api-client/**`
- **注意**：S1 后端功能完整；前端尚为毛坯页（后由 S2 等深加工）。

### [TASK-001] S0 仓库骨架与地基
- **日期**：2026-06-15 ｜ **类型**：chore
- **摘要**：旧 demo 归档 `_reference/`(gitignore)；建 monorepo(apps/api 9 模块 + apps/web + packages/api-client + deploy + scripts)；后端 `mvn test` + ArchUnit 4 规则绿；三端登录骨架。
- **变更文件**：仓库根全量（68 文件首提交）
- **注意**：S0 仍🔵——真 JWT 登录 / 完整 RBAC 待补；ai-coding-ok 当时未装（已于 TASK-006 补）。
