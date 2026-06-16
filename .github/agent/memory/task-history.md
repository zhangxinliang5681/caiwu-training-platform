# 📜 财务综合实训平台 — 任务历史

> 近期任务摘要，给 AI 短期上下文。最新在上，保留最近 ~30 条。详尽过程见 `docs/PRD/<切片>/workpad.md`。

---

## 任务记录

### [TASK-019] S10a 助教 web 入口 + 学生端 ChatPanel（前端）
- **日期**：2026-06-16 ｜ **类型**：feat（web + 前端，承 TASK-016 后端地基）
- **摘要**：**web**：`AssistantController` POST `/api/assistant/messages`（body AskMessageRequest，Idempotency-Key 头）。SecurityConfig **未改**（anyRequest().authenticated() 已覆盖 /api/assistant/**，考核禁用在业务层 AssistantPolicy 裁决，不走路径 RBAC，也避开并发 admin/S5 同改）。ArchitectureTest 加**规则7 assistant_is_outermost**（最外围域）。`AssistantApiIT`（MockMvc+真JWT）2 例（认证问概念 200 / 未认证 401）。**前端**：`apps/web/src/modules/assistant`——`api/assistant.ts`(**裸 fetch** 非生成 SDK，避并发高频改的 api-client，Bearer 取 localStorage；SSE 后续也用它)+barrel+`ChatPanel.vue`(三态条 考核禁用/交卷后精讲/练习/概念 + 气泡 + **取数留痕小标签** + Enter 发送 + crypto.randomUUID 幂等)。Workspace 任务条加「🤖 BizClaw 助手」按钮 + el-drawer 装 ChatPanel，传 studentTaskId/mode/status；submit 成功置 taskStatus=GRADED 解锁精讲态。
- **变更文件**：`finlab-assistant/{dto/AskMessageRequest,web/AssistantController}`、`ArchitectureTest.java`(规则7)、`AssistantApiIT`、`apps/web/src/modules/assistant/**`、`portals/student/workspace/Workspace.vue`
- **测试**：ArchUnit **7/7**；AssistantApiIT 2 + AssistantServiceIT 4 真 MySQL 绿；assistant 单测仍 21；**vue-tsc --noEmit + vite build 绿**；全反应堆 BUILD SUCCESS。
- **注意**：**剩余 S10a**：真 provider 适配器(Anthropic/国产)+config、SSE 流式、OpenAPI/SDK 重生成、E2E（需后端重打 jar 含 V12+assistant 重启 8888——并发会话在用共享实例，**未代重启**）。然后 S10b 教师助手。决策 ADR-007/008。

### [TASK-018] 操作日志真实化 — 决策 + 交接（下个会话续跑，未开工）
- **日期**：2026-06-16 ｜ **类型**：plan/handoff（无代码）
- **摘要**：用户确认操作日志要**做成真实记录**（当前 AdminLogs 是示例稿，无审计表/无捕获/created_by 恒 null）。因本会话上下文将满，用户改在**新会话续做**。完整设计与续跑步骤已写入 `docs/PRD/audit-log/workpad.md`：占 **V13__audit_log.sql**(V11=S5/V12=S10 已占)；bootstrap `com.finlab.audit` 放 PO/Mapper + **AuditInterceptor**(JwtAuthFilter 后,afterCompletion 记 POST/PUT/DELETE /api/**,取 CurrentContext+status→OK/DENY/FAIL+IP,路径→中文动作标签) + `GET /api/admin/audit-logs`(ROLE_ADMIN) + AdminLogs 改查真实 + IT。无侵入不改各 service。
- **变更文件**：`docs/PRD/audit-log/workpad.md`（新增交接稿）；本条
- **下一步（新会话）**：读 `docs/PRD/audit-log/workpad.md` 直接从建表+拦截器开工；开工前 `ls db/migration` 确认 V13 仍空闲。**改后端须重打 8888 jar；多会话并发改共享文件先 Read。**

### [TASK-017] 前端品牌化 + 页面设计打磨 + 操作日志页（纯前端，零冲突）
- **日期**：2026-06-16 ｜ **类型**：feat/UX（纯前端，无后端/迁移，避开并发 V11/S5/S10）
- **摘要**：用户要求加公司名「链友融」+ 页面/登录专业化。① 品牌：系统名=**链友融 · 财务综合实训平台**（index.html title、PortalLayout 顶栏 logo「链」+公司名+系统名、Login 品牌面板、页脚 © 链友融）。② **设计令牌升级** `tokens.css`：品牌渐变/圆角/阴影/中性色 + **对齐 Element Plus 主色 `--el-color-primary` 到品牌蓝**(全站组件统一)+el-card/表头/滚动条全局样式。③ **登录页重设计**：左品牌渐变面板+右表单(图标输入框+3 演示卡片入口)，响应式。④ PortalLayout 顶栏(logo/品牌/端 chip/头像)+侧栏(圆角 active=brand-soft)+上下文条打磨。⑤ **操作日志页 AdminLogs.vue**(替占位)：读侧设计稿——info 横幅(业务表已留痕,集中审计待后端)+筛选条+审计表，7 条示例含"分配岗位 出纳+记账→拒绝·不相容职务分离"红标。
- **变更文件**：`apps/web/{shared/styles/tokens.css, index.html, portals/Login.vue, app/layouts/PortalLayout.vue, portals/admin/AdminLogs.vue, app/router}`
- **测试**：vue-tsc+vite build 绿；verify.sh exit 0；Playwright E2E 4/4 无回归（demo 按钮改原生 button 文案"学生端"等，getByRole 正则仍命中）；截图 redesign-* 已存 e2e/screenshots。
- **注意**：纯前端，未碰后端/迁移/S5/S10 文件。操作日志为示例版式稿，真实审计待后端。注：TASK-016 被 S10a 助教后端占用（并发会话）。

### [TASK-016] S10a BizClaw 助教后端地基（policy+engine+tools+service+DB，IT 全绿）
- **日期**：2026-06-16 ｜ **类型**：feat（白盒：助教防作弊裁决 + Tool-calling 编排）
- **摘要**：新增最外围域 `finlab-assistant`，TDD 落 S10a 后端地基（仍用 Mock provider，无需 API Key）。**纯领域白盒**：`AssistantPolicy`（角色×模式×作答状态→工具白名单：考核全禁/练习不泄答案/交卷后解锁标准答案/教师全权，单测8）、`AssistantConversationEngine`（agentic loop：裁决拒绝短路不调LLM、白名单外工具拒 ASSISTANT_TOOL_FORBIDDEN、轮次上限 LOOP_EXCEEDED、token+grounding 累计，单测5）、`PromptAssembler`。**SPI**：`LlmClient`(chat/chatStream)+中性 LlmRequest/Message/ToolSpec/ToolCall/Turn（loop 在引擎不在适配器→适配器极薄）。**工具集** `AssistantToolGateway`（5 工具映射 accounting-api/grading 公开接口，账套/期间/作答 id 一律取服务端 ctx、仅 accountCode 收模型入参；GRADING_FINDINGS 不泄标准答案数字、STANDARD_ANSWER 受白名单控；单测8）。**V12__assistant.sql**（conversation/message，红线齐全）。**AssistantServiceImpl**（@Service，无 @Transactional 保留痕）：**上下文服务端可信派生**（mode/status/账套经 TrainingService 按当前学生作答派生，前端伪造 mode 绕不过考核禁用；非本人作答 ASSISTANT_TASK_NOT_FOUND）、裁决拒绝落 DENIED 留痕、幂等键落 ASSISTANT 行、异常落 FAILED+抛 ASSISTANT_UNAVAILABLE（旁路）。
- **变更文件**：`finlab-assistant/**`（新模块，pom 依赖 common/accounting-api/grading/training/mybatis-plus/jackson）、父 pom（注册 module+depMgmt）、`finlab-bootstrap/pom.xml`（加 assistant 依赖）、`V12__assistant.sql`、`AssistantServiceIT`
- **测试**：assistant 单测 **21**（policy8+engine5+gateway8）；**AssistantServiceIT 4/4 真 MySQL**（练习可答+取数留痕+落库 / 幂等 / 考核 DENIED 留痕 / 纯概念无工具）；ArchUnit 6/6；全反应堆 BUILD SUCCESS。决策见 ADR-007/008。
- **注意**：**剩余 S10a**：web 层(AssistantController + SSE + SecurityConfig /api/assistant/** + ArchUnit assistant 断言) + 真 provider 适配器(Anthropic/国产)+config + OpenAPI/SDK；然后 S10b 教师助手 + 前端。**并发**：SecurityConfig/packages/api-client 被 TASK-015(admin) 等会话同改，step5 改 SecurityConfig 前务必先 Read。下一个 ADR 看 decisions-log 末尾顺延。

### [TASK-015] 管理端用户/岗位管理（做厚 admin，零冲突收口 S0 缺口）
- **日期**：2026-06-16 ｜ **类型**：feat（管理端；选"零冲突"方向避开并发的 S5/S10）
- **摘要**：S0 建了 `UserService.assignPosts`(不相容职务分离白盒校验)但**一直无端点/UI**——本次补齐。iam 加 `UserService.listUsers/createUser`(+UserMapper/PasswordEncoder 注入；createUser 账号唯一校验、BCrypt、id=max+1 避开种子固定 id)、`AdminUserController`(GET/POST /api/iam/users、PUT /{id}/posts)、DTO(AdminUserView/CreateUserRequest/AssignPostsRequest/IdResponse[iam 自有,不依赖 accounting-api])。SecurityConfig 加 `/api/iam/users/** ROLE_ADMIN`。前端 modules/iam/api/users + AdminUsers.vue(用户表+建用户 dialog+分配岗位 dialog,冲突岗位保存时后端 400 提示),路由 /admin/users 替占位。**复用现有 V9 表,零迁移,不碰 S5/S10 文件**。
- **变更文件**：`finlab-iam/{UserService,dto/*,web/AdminUserController}`、`SecurityConfig`、`apps/web/{modules/iam/api/users.ts,index.ts,portals/admin/AdminUsers.vue,app/router}`、`packages/api-client`(regen)、`AdminUserIT`
- **测试**：AdminUserIT 2（列表含种子/建用户/分配出纳+记账→400 INCOMPATIBLE_DUTIES/相容通过 + 非管理员 403/401）真 MySQL 绿；ArchUnit 6/6；verify.sh exit 0。**不相容职务分离白盒规则首次有 UI 入口**。
- **注意**：**未重打/重启共享 8888 后端**——避开 S5/S10 并发会话在用的运行实例；IT+build 已证。要在浏览器用 /admin/users 需有人重启后端(含全员工作树最新)。这不是编号切片，属 S0/admin 增厚。

### [TASK-014] S4 教师端 — 补 grill-me 正式立项（转正 ✅）
- **日期**：2026-06-16 ｜ **类型**：docs（立项收口，无业务代码改动）
- **摘要**：把 S4 从"功能完成/WIP"补成正式立项。spec.md 加 **grill-me 审讯纪要（Q1-Q6 拍板）**：Q1 题库/统计**全教师共享**（用户拍板，有意非缺口，按教师隔离列入不做）；Q2 发布=标准答案快照复制（案例改不影响已发布任务）；Q3 统计用生效分；Q4 及格线固定 60；Q5 读时实时聚合；Q6 不碰他域 infra（ArchUnit 强制）。平台红线核对过（账套/岗位/留痕/软删）。CLAUDE.md §12 S4 🔵→✅、§1 当前切片行同步（S0-S4 done，S5 另会话进行中）。
- **变更文件**：`docs/PRD/S4-teacher/spec.md`、CLAUDE.md §1/§12、project-memory、本文件
- **注意**：S4 立项决策已锁；无代码改动故未重跑构建（上一条 TASK-012 已 verify 绿）。**并发告警**：本会话期间另有 S5(出纳,HTML demo 步) + S10(BizClaw 智能助教,grill-me 立项 TASK-013) 两会话在同一工作树 + 共享记忆文件，改 CLAUDE/记忆/decisions-log 前务必先 Read（ADR 已到 008，下一个用 ADR-009）。

### [TASK-013] S10 BizClaw 智能助教 — grill-me 立项
- **日期**：2026-06-16 ｜ **类型**：docs/设计（grill-me P0 正式立项，未写业务代码）
- **摘要**：用户要求加 BizClaw 智能 AI 辅助学生/教师处理与解答实训内容。先架构设计咨询，再按 CLAUDE.md §9 P0 走 6 轮 grill-me 审讯锁定边界，产出 `docs/PRD/S10-bizclaw-assistant/{spec.md,workpad.md}`。**关键边界（用户逐条拍板）**：①考核模式**全禁**助手，仅练习+交卷后可用；②**Tool-calling 架构**——AI 经系统只读接口工具自取数据再回复，管控点=工具白名单由纯 Java `AssistantPolicy` 按 角色×模式×作答状态裁决（白盒防作弊）；③标准答案工具学生侧**交卷后才解锁**，工具强制带 CurrentContext 只读本人当前账套；④hintLevel 教师逐题设；⑤AI 生成标准答案=**草稿，教师手动保存才生效**，学情/评语纯参考不写判分库；⑥AI **旁路绝不阻塞**记账/判分，失败落记录+提示，额度/并发管理员配、学校付费、幂等去重；⑦**双轨可切换 provider**（LlmClient SPI，密钥走环境变量）；⑧概念答疑 MVP 用模型自身知识+prompt 约束（知识库二期）；⑨会话持久留存，学生可看不可删、教师/管理员可查。⑩**MVP 两端都做**，内部拆 S10a(地基+学生答疑)/S10b(教师助手)/S10c(加固)。用户直接决策签字，**跳过 HTML demo 直接进 Vue**，验收四条端到端全用真模型真数据。
- **变更文件**：`docs/PRD/S10-bizclaw-assistant/{spec.md,workpad.md}`（新增）；`decisions-log.md`（ADR-007/008）；本文件
- **注意**：新增域模块 `finlab-assistant` 复用 teaching 的"只引他域公开接口"范式（ADR-006），最外围无环。下一步从 step4(前端原型) 或 step6/7(后端地基) 起，开工前与用户确认入口。CLAUDE.md §12 切片清单行 + project-memory 当前阶段行由用户亲自维护，未代改。

### [TASK-012] S4 节点收口：术语 + 边界硬化 + 复核
- **日期**：2026-06-16 ｜ **类型**：chore/docs（S4 节点完成的形式收尾）
- **摘要**：把 S4 从"功能绿"推进到"节点完成"。① ubiquitous-language 补 §7 教学组织术语（case/caseStandardLine/publishCase/progress/taskStats/distribution/passRate）。② **ArchUnit 加 2 条规则** training_infra_not_leaked/grading_infra_not_leaked，把"外围域不碰他域 .infra"从约定升级为测试强制（**ArchUnit 6/6 绿**）——坐实 ADR-006。③ decisions-log 补 **ADR-006**（teaching 复用上游公开接口聚合，不建独立读模型/不碰他域表）。④ S4 workpad 写 §7 十问复核。module-map 已准确无需改。
- **变更文件**：`docs/ubiquitous-language.md`(§7)、`ArchitectureTest.java`(+2 规则)、`.github/agent/memory/decisions-log.md`(ADR-006)、`docs/PRD/S4-teacher/workpad.md`、CLAUDE.md §12 S4、project-memory(ArchUnit 6)
- **测试**：ArchitectureTest 6/6；verify.sh exit 0。
- **注意**：S4 五项子功能齐 + IT + E2E 4/4 + 形式收尾完成；仍差 grill-me 正式立项一步（用户口径 WIP）。training/grading 未拆 -api，故用"infra 不外溢"等效保护其内部。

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
