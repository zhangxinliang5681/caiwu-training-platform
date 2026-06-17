# 操作日志真实化 — workpad（交接续跑凭据）

切片性质：管理端/横切增强（非编号业务切片）｜ 决策：2026-06-16 用户拍板**做成真的** ｜ 状态：✅ **已实现**（TASK-022 / ADR-010）

> ✅ 完成（2026-06-16）：V13 建表 + bootstrap `com.finlab.audit`(AuditInterceptor/AuditActions/AuditWebConfig/PO/Mapper/AuditLogView/AuditController) + SecurityConfig `/api/admin/** ROLE_ADMIN` + openapi/SDK + AdminLogs.vue 改真实拉取。
> 验证（隔离 HEAD worktree，避并发 S10 破坏）：bootstrap 单测+ArchUnit 10/10、AuditLogIT 3/3 真 MySQL、OpenApiExportIT 绿；主树前端 build 绿。
> 实现取舍 vs 原设计：结果分类落定 **2xx=OK / 5xx=FAIL / 其余4xx(含400业务驳回、403)=DENY**；target MVP 存请求路径；动作映射用 method+path 正则(AuditActions，可单测)。**已知限制**：安全过滤链级 403（如学生 POST 教师端点）不进 Dispatcher→拦截器不捕获；业务级驳回(400)记 DENY。
> 待办（环境恢复后）：等 S10 会话修复 assistant 编译 → 主树重打 8888 jar(自动跑 V13) → 浏览器/E2E 实跑 AdminLogs；verify.sh 整体复绿。


> 背景：当前 `AdminLogs.vue` 是示例版式稿（写死 DEMO_LOGS），**无审计表、无捕获、created_by/updated_by 恒 null**。本任务把它做成真实记录。

## 迁移号（重要）
- **占 `V13__audit_log.sql`**。V11=S5 出纳、V12=S10 助教(assistant.sql) 已分定，勿撞。开工前先 `ls db/migration` 确认 V13 仍空闲（多会话并发，若被占则顺延 V14 并改本文件）。

## 设计（已定方向，可直接实现）
### 1. 审计表 V13__audit_log.sql
```
audit_log(
  id BIGINT PK AUTO, tenant_id BIGINT NOT NULL,
  user_id BIGINT NULL, username VARCHAR(64), role VARCHAR(16),
  action VARCHAR(64),        -- 中文动作标签(路径映射)
  method VARCHAR(8), path VARCHAR(200),
  target VARCHAR(200) NULL,  -- 对象(MVP 可空或存 path 尾段)
  result VARCHAR(8) NOT NULL,-- OK / DENY / FAIL
  ip VARCHAR(45), created_at DATETIME(3) NOT NULL,
  PRIMARY KEY(id), KEY idx_audit_time(created_at), KEY idx_audit_user(user_id))
```
（审计表只增不改，无需 version/软删/updated。）

### 2. 捕获机制（无侵入，不改各 service）
- 放 **bootstrap** `com.finlab.audit`（AuditLogPO/Mapper + AuditInterceptor + AuditController）——bootstrap 已有 web/security 且依赖 common；避免新建模块 + 不动 S5/S10 的 pom。（备选：独立 finlab-audit 模块，但当前并发期不建议动父 pom。）
- `AuditInterceptor implements HandlerInterceptor`（或 OncePerRequestFilter），注册在 **JwtAuthFilter 之后**（CurrentContext 已就绪）。`afterCompletion` 里：
  - 只记 `POST/PUT/DELETE` 且路径 `/api/**`（GET 不记，降噪）；跳过 `/api/auth/login` 由 AuthController 单独记成功登录(可选 MVP 跳过)。
  - 取 `CurrentContext.userId/tenantId` + 从 token 拿不到 username/role 时可从 SecurityContext principal(AuthenticatedUser) 取；result = 2xx→OK / 403→DENY / 其它→FAIL；ip = `X-Forwarded-For` 优先否则 `req.getRemoteAddr()`；action = 路径映射表(见下)。
  - 写一条 AuditLogPo（注意：拒绝场景如不相容职务分离是 service 抛 BusinessException→GlobalExceptionHandler 返 400，会被记为 FAIL/DENY，符合预期）。
- **路径→动作标签** 映射建议（简单 startsWith/正则即可）：
  `POST /api/training/tasks`→发布任务；`/submit`→提交判分；`/start`→开始作答；`/review`→复核改分；
  `PUT /api/grading/tasks/*/standard`→维护标准答案；`POST /api/teaching/cases`→新建案例；`/publish`→发布案例；
  `POST /api/iam/users`→新建用户；`PUT /api/iam/users/*/posts`→分配岗位；`POST /api/account-sets`→建账；`/vouchers`→记账过账；`/activate`→激活账套。

### 3. 查询端点
- `GET /api/admin/audit-logs`（**ROLE_ADMIN**，SecurityConfig 加规则）——参数 `?page=&size=&role=&result=&kw=`，按 created_at desc。返回分页或最近 N 条（MVP 最近 200）。
- DTO AuditLogView(id, createdAt, username, role, action, target, result, ip)。

### 4. 前端
- `AdminLogs.vue`：删 DEMO_LOGS，改调 `modules/iam`(或新 admin api) 拉真实数据；现有筛选条(搜索/角色/结果/日期)接服务端或前端过滤；保留 info 横幅但改文案为"真实审计留痕"。
- SDK：改端点后跑 OpenApiExportIT 重导 openapi + `pnpm --filter @finlab/api-client generate`。

### 5. IT（真 MySQL）
- 管理员登录→发布任务→`GET /api/admin/audit-logs` 含该条(action=发布任务,result=OK)；
- 管理员给用户配 出纳+记账→审计含 DENY/FAIL 一条；
- 非管理员 GET audit-logs → 403。

## 验收
后端 IT 绿 + ArchUnit(bootstrap 内 audit 包无边界问题) + 前端 build + AdminLogs 显真实数据 + verify.sh exit0 + E2E 不破。

## 注意（多会话并发）
- 改 `SecurityConfig` / `bootstrap pom` / openapi / SDK 时先 `git status` 看 S5/S10 是否同时在改；先 Read 再写共享文件。
- 改后端须重打 fat jar + 重启 8888（会带上全员工作树最新；先确认不打断其他会话在跑的测试）。
