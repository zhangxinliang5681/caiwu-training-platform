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

### ADR-006: 教师端（teaching）复用上游公开接口聚合，不建独立读模型、不碰他域内部表

- **日期**：2026-06-16 ｜ **状态**：✅ 已采纳 ｜ **决策者**：架构（S4）
- **背景**：S4 教师端要做题库/案例库 + 进度看板 + 成绩统计，需要任务与作答数据，这些归 training/grading 所有。
- **方案对比**：(A) teaching 直接读 training/grading 的表（student_task/grading_result）建独立读模型 vs (B) 只调它们的公开接口（listTasks/listTaskSubmissions/setStandard/publishTask）聚合。
- **决策**：选 **B**。teaching 自有表仅 `training_case`+`case_standard_line`（题库）；发布=`publishTask`+`setStandard`；统计/看板全部聚合 `listTaskSubmissions`。**新增 ArchUnit 规则** `training_infra_not_leaked`/`grading_infra_not_leaked`，把"外围域不得依赖他域 .infra"从约定升级为**编译期测试强制**（共 6 条规则）。
- **理由**：保持模块边界（呼应 ADR-002）；training/grading 未拆 -api，故用"infra 不外溢"规则等效保护其内部；避免重复读模型与跨域表耦合。代价=聚合走接口有 N+1（教师端规模可接受）。
- **影响**：teaching 不依赖 training/grading 的 infra；后续若性能需要可在 training/grading 内加专用聚合查询接口，而非让 teaching 直读表。

### ADR-007: BizClaw 智能助教用 Tool-calling + 纯 Java AssistantPolicy 工具白名单，而非静态上下文注入

- **日期**：2026-06-16 ｜ **状态**：✅ 已采纳 ｜ **决策者**：用户拍板（S10 grill-me）
- **背景**：S10 要给学生/教师配 AI 助教读真实账目答疑。核心矛盾=既要 AI 能精准解读账目，又要严防作弊（考核作弊、答案泄露、越权读他人账套）。
- **方案对比**：(A) 静态上下文注入——提问时把账目快照塞进 prompt vs (B) **Tool-calling**——AI 通过系统只读接口工具自取数据再分析。
- **决策**：选 **B**。新增最外围域 `finlab-assistant`（依赖 accounting-api/training/grading/teaching/common，无人依赖它，无环，复用 ADR-006 范式只引他域公开接口）。**防作弊管控点 = 工具白名单**，由纯 Java `AssistantPolicy` 按 `角色×模式×作答状态×hintLevel` 裁决，服务端强制、绝不信前端：考核模式空白名单(全禁)；练习模式仅"本人当前账套只读"工具(试算平衡/凭证/科目/findings 结论)；标准答案工具仅"教师"或"学生且已交卷"才进白名单。所有工具强制注入 `CurrentContext.tenantId+userId+accountSetId`(只读本人当前账套，堵越权)。`AssistantPolicy` 单测可白盒审(类比 `IncompatibleDuties`)。
- **理由**：工具白名单比"塞什么上下文"更硬——AI 根本拿不到禁区数据的工具，从源头杜绝泄露；纯 Java policy 可逐行审+单测；账目精准度由按需取数保证。
- **影响**：表 `assistant_conversation`/`assistant_message`(V11，message 记 grounding_refs 留痕谁调了哪些工具)；`LlmClient` SPI 须支持 tool-calling 协议；`SecurityConfig` 加 /api/assistant/** 规则但**业务级 mode 裁决在 AssistantPolicy**(不靠路径式 RBAC)；ArchUnit 加 assistant 边界断言。

### ADR-008: AI 助教全程旁路非阻塞 + 双轨可切换 LlmClient SPI + AI 产出绝不直接生效

- **日期**：2026-06-16 ｜ **状态**：✅ 已采纳 ｜ **决策者**：用户拍板（S10 grill-me）
- **背景**：LLM 是外部依赖会超时/限流/挂/烧 token；职校可能内网部署、出网受限需国产模型；AI 产出若直写判分库会污染白盒判分。
- **决策**：
  - **旁路原则**：AI 全程不阻塞记账/判分主流程；LLM 故障 → 落失败记录 + 前端提示"助手暂时不可用"，主系统无感。
  - **双轨 SPI**：领域层只认 `LlmClient`(chat/chatStream)；`finlab.assistant.provider=anthropic|<国产>` 经 `@ConditionalOnProperty` 注入适配器，密钥走环境变量(红线)；`AssistantPolicy`/`PromptAssembler` 零改动可换厂商；单测 Mock LlmClient 不真打 LLM。
  - **AI 产出只读不写判分**：AI 生成标准答案=草稿填表单，教师逐行确认手动保存才走 `setStandard`；学情分析/评语纯参考不写 score/grading_result。
  - **成本/并发**：额度/并发由管理员后台配置(学校付费)，尽量不限速，Redis 计数按需启用；发消息带 Idempotency-Key 去重防重复 LLM 调用。
  - **知识来源**：MVP 概念答疑用模型自身知识 + prompt 约束(中国现行会计准则口径，拿不准让学生问老师)；受控知识库/向量 RAG 二期。
- **理由**：旁路保主流程 SLA；SPI 适配内网/合规(国产模型)且不改领域逻辑；AI 产出隔离生效路径守判分白盒红线；幂等防烧钱。
- **影响**：选型分层建议 Sonnet 4.6(答疑/错题)/Haiku 4.5(分类判定)/Opus 4.8(学情分析)，国产侧同档对应；管理端加 assistant 配置页；会话持久留存(学生可看不可删，教师/管理员可查，软删作后台管理)。
