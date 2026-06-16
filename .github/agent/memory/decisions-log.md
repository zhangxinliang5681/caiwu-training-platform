# 📝 财务综合实训平台 — 技术决策日志 (ADR)

> 记录重要技术决策，使其可追溯。新决策追加在末尾。格式参考 [ADR](https://adr.github.io/)。

---

## ADR 模板

```markdown
### ADR-{编号}: {标题}
- **日期**：YYYY-MM-DD ｜ **状态**：✅ 已采纳 / ❌ 已废弃 / 🔄 已替代 ｜ **决策者**：{人/Agent}
#### 背景 / 方案对比 / 决策 / 理由 / 影响
```

---

## 决策记录

### ADR-001: 后端用 Spring Boot + MyBatis-Plus（Java 17），不用 .NET

- **日期**：2026-06-15 ｜ **状态**：✅ 已采纳 ｜ **决策者**：用户拍板
- **背景**：财会实训平台需选后端技术栈。
- **方案对比**：Java(Spring Boot) vs .NET vs Node。
- **决策**：Java 17 + Spring Boot 3 + MyBatis-Plus + MySQL + Flyway。
- **理由**：职校财会就业对口（用友/金蝶皆 Java 系），生态成熟、招聘对口。
- **影响**：定调整个后端；前端 Vue3+TS。

### ADR-002: 后端 Maven 多模块、仅核算引擎拆 api/core、ArchUnit 守边界，放弃 Spring Modulith

- **日期**：2026-06-15 ｜ **状态**：✅ 已采纳 ｜ **决策者**：架构
- **背景**：要让"核算引擎是内核、外围域不得侵入"在物理层面成立。
- **方案对比**：单体包内分层（靠约定）/ Spring Modulith（更轻，运行期校验）/ Maven 多模块（编译期物理隔离）。
- **决策**：Maven 多模块、一域一模块；只核算引擎拆 `accounting-api`(契约)+`accounting-core`(实现)，外围域只依赖 `-api`；仅 bootstrap 可执行；ArchUnit 4 规则守包级边界。
- **理由**：依赖方向由 classpath **物理强制**（反向依赖编译不过），比约定/运行期校验更硬；契约/实现分离再加 ArchUnit 双保护。
- **影响**：新增域=新模块并在父 POM 注册；外围域引核算只能 import `*-api`。

### ADR-003: 核算引擎与判分引擎领域逻辑用纯 Java（不依赖 Spring/DB），持久化隔离在 infra

- **日期**：2026-06-15 ｜ **状态**：✅ 已采纳 ｜ **决策者**：架构
- **背景**：借贷平衡/结转/判分是白盒重点，需可逐行审、可快速单测。
- **决策**：领域核心（Voucher/Ledger/TrialBalance/三表/ProfitCarryForward/GradingEngine）写成无框架依赖的纯 Java；PO/Mapper 持久化适配放各模块 `infra` 包；Service 编排。
- **理由**：纯领域可不起 Spring 上下文单测（毫秒级），白盒规则集中可审；持久化变化不污染领域。
- **影响**：领域↔PO 需手工映射（PO→domain 还原）；集成测试用 Testcontainers 真 MySQL（failsafe / `mvn verify`）。

### ADR-004: 自动判分采用"期末科目余额结果比对"，而非"凭证逐笔比对"；标准答案按科目余额+权重维护；幂等与人工复核

- **日期**：2026-06-16 ｜ **状态**：✅ 已采纳 ｜ **决策者**：架构（S2）
- **背景**：实训需自动判分，要稳健且贴合会计判分惯例。
- **方案对比**：凭证逐笔比对（强依赖解题路径、易误判同义分录）/ 期末科目余额结果比对（只看最终账面）。
- **决策**：标准答案 = 每任务一组（科目 + 应在方向 + 期末余额 + 考点权重）；判分 = 学生账套科目余额表期末余额逐条比对，结论 CORRECT/WRONG_AMOUNT/WRONG_DIRECTION(余额做反方向)/MISSING(漏做/零余额)；分数 = Σ得分权重÷Σ总权重×100（BigDecimal HALF_UP）。提交判分幂等（`student_task_id` 唯一 + 删旧重插）。教师人工复核改分：**生效分 = reviewedScore ?? autoScore**，保留自动分可追溯；改分写回经 training 编排（grading 不依赖 training）。
- **理由**：与学生解题路径解耦，稳健；按科目余额建标准答案=考点即权重，教师易维护；保留自动分满足教学留痕。
- **影响**：grading 只读 `ReportingService.trialBalance`（accounting-api），绝不改账；表 grading_standard_line / grading_result(+review 列, V8) / grading_result_line。

### ADR-005: S0 认证授权——无状态 JWT + BCrypt + 路径式 RBAC + 不相容职务分离（白盒）

- **日期**：2026-06-16 ｜ **状态**：✅ 已采纳 ｜ **决策者**：用户拍板"完整锁定"
- **背景**：S0 之前是前端 Demo 假登录（client-side loginAs），无真实认证/授权。需补真登录 + RBAC。
- **方案对比**：有状态会话(Session/Redis) vs 无状态 JWT；RBAC 注解(@PreAuthorize 耦合业务模块) vs 路径式(集中 SecurityConfig)。
- **决策**：
  - **JWT 无状态**（jjwt HS256，密钥 `finlab.jwt.secret` 环境变量覆盖）；口令 **BCrypt**。
  - 认证落 `finlab-iam`：`AuthService.login`(校验→签发)、`JwtService`(签发/解析)、`AuthController`(/api/auth/login、/me)、`DemoUserSeeder`(启动幂等建 admin/teacher/student，固定 id 对齐前端，口令 finlab123)。V9 表 sys_user + user_post。
  - **安全配置在 bootstrap**（`SecurityConfig`+`JwtAuthFilter`，com.finlab.security）：无状态；放行 /api/auth/** 与文档；**路径式角色门**（POST /api/training/tasks、PUT /grading/.../standard、/submissions、/review = ROLE_TEACHER；其余 /api 须认证）——不在业务模块加 @PreAuthorize，避免耦合 spring-security。
  - **不相容职务分离**做成纯 Java `IncompatibleDuties`（白盒单测）：出纳↔记账/审核/主管、制单↔审核、记账↔审核互斥；`UserService.assignPosts` 分配前校验。前端 `v-permission` 指令按岗位呈现。
  - 前端：`api/client.ts` openapi-fetch 中间件挂 Bearer + 401 清会话跳登录；`session.login` 真登录存 token；Login.vue 真表单 + Demo 按钮调真 /login。
- **理由**：JWT 契合前后端分离 + 水平扩展（项目早有此设计）；路径式 RBAC 保持业务模块不依赖安全框架（呼应 ADR-002 边界）；职务分离纯 Java 可白盒审。
- **影响**：所有 /api 受保护；既有 MockMvc IT 加 `@WithMockUser`；E2E 用真登录取 token。token 含 userId/tenantId/role/posts。
- **2026-06-16 补**：已落地 `CurrentContext`（finlab-common 的 ThreadLocal，横切只进 common；JwtAuthFilter 认证后 set、请求结束 finally clear）。各服务 `DEFAULT_TENANT=1L` 全删 → 改 `CurrentContext.tenantId()`（未设回退 1，使服务层 IT 直调仍绿）；training/grading 控制器的 studentId/reviewerId **不再由客户端传**，改 `CurrentContext.requireUserId()` 取当前登录用户（堵越权）。`ReviewScoreRequest` 去掉 reviewerId。前端 SDK 同步：student-tasks/start/submit 去 studentId 查询参，review 去 reviewerId。
