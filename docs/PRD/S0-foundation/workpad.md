# S0 · 仓库初始化与地基 — workpad（认证授权补完）

切片：S0-foundation ｜ 阶段一 ｜ 补完日：2026-06-16

## 状态
✅ **S0 完成**。骨架 + verify 绿（2026-06-15）→ ai-coding-ok 三层记忆（2026-06-16，见 [[S2 workpad]]/TASK-006）→ 真认证授权（本文，TASK-007）。

## 本次补完：真认证授权（白盒）
判分口径之外，S0 的白盒点是「认证授权 / 岗位 RBAC / 不相容职务分离」。完整锁定（用户拍板）。

### 后端（finlab-iam + bootstrap security）
- [x] V9 `sys_user` + `user_post`（不相容职务分离在应用层校验，不靠 DB 约束）。
- [x] `IncompatibleDuties`（纯 Java 白盒）：出纳↔记账/审核/主管、制单↔审核、记账↔审核互斥；单测 **IncompatibleDutiesTest 5 例**。
- [x] `JwtService`（jjwt HS256，密钥 `finlab.jwt.secret` 环境变量覆盖）；`AuthService.login`（BCrypt 校验→签发，失败统一 AUTH_BAD_CREDENTIALS）；`UserService.assignPosts`（分配前校验职务分离）；`AuthController` `/api/auth/login`、`/me`；`DemoUserSeeder`（启动幂等建 admin/teacher/student，固定 id 1/1001/2023310101，口令 finlab123）。
- [x] `SecurityConfig`（com.finlab.security，bootstrap）：无状态；放行 `/api/auth/**`+文档；**路径式 RBAC**——POST `/api/training/tasks`、PUT `/grading/.../standard`、GET `/submissions`、POST `/.../review` = ROLE_TEACHER；其余 `/api` 须认证。`JwtAuthFilter` 解析 Bearer→置 ROLE_*+POST_* 权限。**不在业务模块加 @PreAuthorize**（不耦合安全框架，呼应 ADR-002）。
- [x] 既有 `RestApiIT` 加 `@WithMockUser`；新增 `AuthApiIT` 5 例（登录/me 含角色岗位、错误口令 400、无 token 401、学生发布 403/教师 200、职务分离冲突）。

### 前端（apps/web）
- [x] `api/client.ts` openapi-fetch 中间件：请求挂 `Authorization: Bearer`、响应 401 清会话跳登录（读 localStorage，不 import store 避免循环）。
- [x] `stores/session.ts` 真登录：`login(username,password)` 存 token/role/posts；`isLoggedIn` 看 token。
- [x] `modules/iam/api/auth.ts`（login/me）+ barrel；`Login.vue` 真表单 + Demo 按钮调真 `/login`；`shared/directives/permission.ts` `v-permission`（按岗位呈现）注册进 main.ts。

## 验证
- 后端：iam 单测 5 + AuthApiIT 5 + RestApiIT 2（真 MySQL）全绿；ArchUnit 4/4（新 security/iam 切片不破边界）。
- E2E：Playwright 3 例改**真 JWT 登录**取 token 全绿（学生满分闭环 / 我的成绩 / 教师改分）。
- `verify.sh` exit 0。
- 后端 8888（fat jar 含 V9）+ 前端 5173 在跑；浏览器真登录 student/teacher/admin（finlab123）。

## 测试矩阵（全项目）
后端单测 17（accounting 8 + grading 4 + iam 5）+ IT 23（+AuthApiIT 5）+ Playwright E2E 3。

## 决策
ADR-005（认证授权：无状态 JWT + BCrypt + 路径式 RBAC + 不相容职务分离白盒）。

## 收尾（2026-06-16，已完成）
- [x] **租户/用户从 token 取**：新增 `CurrentContext`（finlab-common ThreadLocal，横切只进 common）；`JwtAuthFilter` 认证后 set、finally clear。删除 accounting/training/grading 全部 `DEFAULT_TENANT=1L` → `CurrentContext.tenantId()`（未设回退 1，服务层 IT 直调仍绿）。training/grading 控制器 studentId/reviewerId 不再由客户端传 → `CurrentContext.requireUserId()`（堵越权）；`ReviewScoreRequest` 去 reviewerId。前端 SDK + 调用方同步去参。全测试矩阵 + E2E 3 + verify.sh 全绿。

## 剩余（非阻塞，留待后续）
- 用户管理/课程/操作日志等管理端页仍占位（需更多 iam/teaching 端点）。
- prod 环境密钥/种子口令务必用环境变量覆盖并禁用 DemoUserSeeder。
