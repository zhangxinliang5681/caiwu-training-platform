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

### ADR-009: S5 出纳实训——对账并入 accounting-core；出纳日记账独立账簿+月末账账核对；银行对账确定性判分（AI 拆 S5b 不计分）

- **日期**：2026-06-16 ｜ **状态**：✅ 已采纳 ｜ **决策者**：用户拍板（拆 S5a/S5b、签字直接拍板）
- **背景**：S5 出纳实训需现金/银行日记账 + 银行对账 + 余额调节表；判分可与另一会话 AI 基建(S10)结合。
- **决策**：
  - **对账能力并入 `accounting-core`**（核算引擎白盒，复用 AccountBalanceQuery；避免与并发 S10a 抢父POM/ArchUnit/bootstrap）。
  - **拆 S5a/S5b 先做 S5a**（不含 AI）；S5b(AI 判分诊断/反馈)待 S10 就绪作其工具/policy 薄消费者。
  - **出纳日记账独立账簿 + 月末账账核对**（出纳记日记账、会计记总账；账账相符 = 出纳银行日记账期末 vs 总账 1002 期末）；与对账单差异即未达账项(四类)。
  - **银行对账确定性判分**：纯 Java `ReconciliationGrading` 结果比对+权重(BigDecimal HALF_UP)——调平+调节后余额 / 未达逐项(类别+金额)；**红线：涉钱/平衡/分类判分必确定性可逐行审，AI 不参与计分**(S5b 仅诊断不改分)。勾对口径=方向+金额一致为已达，余者四分类。幂等：录对账单/对账按账套×期间删旧重建。
- **理由**：白盒集中可审；独立账簿坐实真实分工与多方核对考点；确定性判分守红线、与 AI 解耦；并入现模块降并发冲突。
- **影响**：Flyway **V11**(cashier 5 表；S10a 用 V12 错开)；accounting-api 加 CashierService/ReconciliationService；accounting-core 加 domain(BankReconciliation/Statement/Grading + ReceiptPayment/OutstandingType…)+infra+web；前端 cashier API + CashierWorkspace。术语见 ubiquitous-language §3.4。

### ADR-010: 操作审计日志——bootstrap 内无侵入 HandlerInterceptor + 只增不改表，按 HTTP 状态分类结果

- **日期**：2026-06-16 ｜ **状态**：✅ 已采纳 ｜ **决策者**：用户拍板"做成真的"
- **背景**：管理端操作日志页此前是写死示例稿（无审计表/无捕获），需把"谁在何时对什么做了什么、结果如何"做成真实留痕。
- **方案对比**：(A) 在每个 service/controller 手写埋点 vs (B) **统一 HandlerInterceptor 在 afterCompletion 旁路捕获**；(C) 独立 finlab-audit 模块 vs **放 bootstrap `com.finlab.audit`**。
- **决策**：选 **B + bootstrap 内聚**。`AuditInterceptor`（HandlerInterceptor）只记 **POST/PUT/DELETE /api/\***（GET 降噪、跳过 /api/auth），`afterCompletion` 取 `CurrentContext`(userId/tenantId) + SecurityContext principal(AuthenticatedUser 取 username/role)，写一条 `audit_log`(V13，**只增不改**——无 updated/软删/乐观锁)。动作标签由纯静态 `AuditActions`(method+path 正则映射，未命中"其他操作"，可单测)。**结果分类**：2xx=OK / 5xx=FAIL / 其余 4xx(含 400 业务驳回、403)=DENY。查询端点 `GET /api/admin/audit-logs`(ROLE_ADMIN，租户隔离，最近 200，role/result/kw 过滤)。审计写库失败只记日志不抛（旁路，绝不影响主请求）。
- **理由**：无侵入——不改任何业务 service，新写操作自动被捕获；放 bootstrap 复用其 web/security + 依赖 common/iam，避免并发期动父 pom 建新模块；只增不改符合审计语义。
- **影响/限制**：拦截器在 DispatcherServlet 内执行，**被安全过滤链直接拒绝的 403**（如学生 POST 教师端点）不进 Dispatcher→**不被捕获**；业务级驳回（不相容职务分离 service 抛 BusinessException→400）会记 DENY。表 audit_log；包 `com.finlab.audit`(PO/Mapper/AuditActions/AuditInterceptor/AuditWebConfig/AuditLogView/AuditController)；SecurityConfig 加 `/api/admin/** ROLE_ADMIN`；ArchUnit 7/7 不破（audit 仅依赖 common/iam，无被依赖、无环）。后续可选：登录成功/失败单独记、target 解析为业务对象名、导出。

### ADR-011: S10c 助教加固——租户级开关/额度前置裁决 + 管理端审计复用 /api/admin/** RBAC + 并发限流缓 Redis

- **日期**：2026-06-16 ｜ **状态**：✅ 已采纳 ｜ **决策者**：S10c 加固里程碑（承 ADR-008 旁路非阻塞）
- **背景**：S10 MVP 两端接通后做加固：管理员需配「额度/并发」+ 查会话审计 + 看 token 用量（grill-me 锁定第 5/8 条：额度/并发管理员配；会话持久留存，教师/管理员可查任意学生）。
- **方案对比**：(A) 额度超限落 DENIED 消息留痕 vs **前置抛业务异常不落库**；(B) 审计/配置端点新增 SecurityConfig 路径规则 vs **挂 `/api/admin/assistant/**` 复用既有 `/api/admin/** → ROLE_ADMIN`**；(C) 真做并发限流 vs **缓到 Redis 落地**。
- **决策**：(A) **前置裁决**——`ask` 在幂等命中之后、组工具之前查 `AssistantConfigService`：总开关关→`ASSISTANT_DISABLED_BY_ADMIN`；当日「已应答」(ASSISTANT/OK) 计数≥额度→`ASSISTANT_QUOTA_EXCEEDED`，**直接抛、不污染会话历史**（区别于"考核求助"这类需留防作弊痕的 DENIED）。额度按"已应答"计，精准封顶真实模型调用成本。(B) 管理端控制器 `AssistantAdminController` 仍在 `finlab-assistant.web`，但路径取 `/api/admin/assistant/**`，**复用 ADR-010 已加的 `/api/admin/**` RBAC 规则，不再动 SecurityConfig**（避并发 + 零新增安全面）。(C) `assistant_config`(V14，一租户一行，无行回退默认 enabled=true/quota=50) 仅落 `enabled`+`daily_message_quota` 两个**可强制执行**维度；跨会话并发限流需分布式计数→待 Redis，**不放空字段冒充已实现**。token 用量用 OK-only SQL 聚合（`SUM(CASE WHEN status='OK' ...)`）。审计只读：`AssistantAuditService` 列会话(批量聚合 token，2 查询避 N+1)/查消息明细/租户用量，全程 `CurrentContext.tenantId` 租户隔离。
- **理由**：前置抛异常使配额/开关是"准入闸"语义而非"失败留痕"，会话历史干净；复用 /api/admin/** 零改安全配置、与 audit 一致；额度按已应答计直接对应成本；诚实标注并发限流未做胜过摆放不生效字段。
- **影响/限制**：`AssistantServiceImpl` 构造多注入 `AssistantConfigService`（IT 全绿无回归）；新表 V14；并发限流、按任务维度额度、登录态 token 实时计费为后续；前端 `AdminAssistant.vue` 走裸 fetch（同 ADR 范式，未碰生成 SDK）。

### ADR-012: S6 成本核算实训——并入 accounting-core；同一白盒引擎既算标答又判分；逐环节隔离连环错判分；结转走 S1 凭证引擎

- **日期**：2026-06-16 ｜ **状态**：✅ 已采纳 ｜ **决策者**：用户 grill-me 逐条拍板（7 问，全部真实跑通、不做 demo）
- **背景**：S6 成本核算实训，主白盒点=费用归集/分配/完工在产品划分/产品成本计算/结转。用户拍板三法全做+辅助多法+完工多法+数据源双轨，体量大。
- **决策**：
  - **拆 S6a–S6g 子切片，先做 S6a 品种法最简闭环**（制造费用按工时分配 + 约当产量法含"不计在产品"退化 + 手工录入数据源）；其余方法逐子切片加厚。
  - **能力并入 `accounting-core`**（同核算引擎白盒；复用 Voucher/AccountingService/ReportingService；避让并发 S10/审计抢父POM/ArchUnit/bootstrap）。
  - **同一纯 Java 引擎双用**：`CostAccounting.compute` 既算教师标准答案、又算判分基准；标准答案=引擎算草稿 + 教师可手工覆盖——零口径漂移。
  - **逐环节加权 + 隔离连环错判分**：`CostAccountingGrading` 每环节标准值由引擎从标准上游算出，学生逐项独立比对（`compareTo` 忽略 scale），上一步错不连坐下一步。**红线：涉钱/分配/结转判分确定性可逐行审，AI 不计分**（诊断留后续，类比 S5b）。
  - **完工成本结转走 S1 凭证引擎** `AccountingService.postVoucher`（借 库存商品1405 / 贷 生产成本5001）；重算前幂等、已生成结转凭证走红冲（守"已记账凭证不可直改"红线）。
- **理由**：白盒集中可审；引擎双用杜绝标答/判分不一致；隔离判分公平且能错误定位；结转复用既有过账保证账账一致。
- **影响**：Flyway **V15**(cost_accounting 4 表；原占 V14 与 S10c assistant_config 撞号，礼让顺延)；accounting-api 加 `CostAccountingService`+DTO；accounting-core 加 domain(CostAccounting/CostAccountingGrading)+infra(4 PO/Mapper)+CostAccountingServiceImpl+web(CostAccountingController)；术语见 ubiquitous-language §3.5。**并发观察**：同时段另一会话给 AccountingServiceImpl 加了现金流量强制标注红线(VOUCHER_CASHFLOW_UNTAGGED)——S6 后续涉现金分录需带 cashFlowItemId。剩余 S6a：前端 CostWorkspace + E2E。

### ADR-013: 现金流量项目标注从"出表告警"升级为"记账过账强制"（红线）

- **日期**：2026-06-16 ｜ **状态**：✅ 已采纳 ｜ **决策者**：用户拍板（S0-S3 落地排查）
- **背景**：S1 现金流量表此前仅在出表时归集"已标注"的现金分录，未标注的被静默漏掉（spec 11 把"告警 vs 强制"列为待定）。排查 S0-S3 时用户要求"全部真实落地"，选**强制**。
- **方案对比**：(A) 维持柔性告警（可后补标注，贴近真实软件）vs (B) **记账过账前硬校验**——触及现金类科目的分录未标注现金流量项目即拒绝。
- **决策**：选 **B**。纯 Java `CashFlowTagging`（白盒，与现金流量表口径一致：现金类=编码 1001/1002）：凡触及现金类科目的分录必须挂 `cashFlowItemId`，否则 `postVoucher` 抛 `VOUCHER_CASHFLOW_UNTAGGED` 拒绝过账；**豁免**整张全现金分录（提现/存现等内部划转，不产生现金流量）。规则纯函数单测 6 例；服务层 1 行钩子（balance 校验后）。前端 `VoucherEntry` 对现金类行显示**现金流量项目必选下拉**（`CashFlowItemView` 加 `id` 供挂接）。
- **理由**：与"记账前强制借贷平衡"同级的确定性红线，可逐行审 + 单测；从源头保证现金流量表完整（不再静默漏记）；豁免内部划转符合会计口径。
- **影响**：`CashFlowTagging`(domain)+单测；`AccountingServiceImpl.postVoucher` 加校验；`CashFlowItemView` 加 id（CatalogServiceImpl 同步）；前端 VoucherEntry 现金流量下拉 + 强制提示。**既有 fixtures 适配**：GradingServiceIT/PeriodServiceIT/ReportingServiceIT/TeachingServiceIT 的 `d()/c()` 助手对现金类自动挂 C01；E2E grading-closure 加选现金流量项目。PeriodServiceIT 加拒绝用例。**后续涉现金分录的切片（S5 出纳/S6 成本结转/S7 纳税缴款）须带 cashFlowItemId**。

### ADR-014: 课程管理（教学组织）落地——归 teaching 域、管理员 CRUD 走 /api/admin/**

- **日期**：2026-06-16 ｜ **状态**：✅ 已采纳 ｜ **决策者**：用户拍板（S0-S3 落地排查，"现在做成真的"）
- **背景**：`/admin/courses「课程管理」`自 S0 搭壳起一直是 PlaceholderView 占位（侧栏可见、点进去空页），课程管理不在 S0-S9 切片清单内。排查时用户要求落地成真功能。
- **方案对比**：课程归属——(A) 新建 finlab-course 模块 vs (B) **并入 finlab-teaching**（教学组织域，避并发期动父 POM）；路径/权限——(A) /api/teaching/**(ROLE_TEACHER) vs (B) **/api/admin/courses(ROLE_ADMIN，复用审计已加的 /api/admin/** 规则)**。
- **决策**：选 **B+B**。`course` 表(V16，软删+乐观锁+审计字段)；finlab-teaching 加 `CourseService/Impl`+`CoursePO/Mapper`+dto+`CourseController(/api/admin/courses)`；CRUD（code 租户内唯一、软删、租户隔离）。前端 `AdminCourses.vue` 替占位，路由删 `ph('课程管理')`（PlaceholderView 仅此一处用，连带删 `ph` 定义）。
- **理由**：并入 teaching 不动父 POM/ArchUnit（并发友好）；/api/admin/** 复用审计 RBAC 规则零新增安全配置；MVP 先把可见占位做成真实 CRUD。
- **影响**：V16 course 表；teaching 模块加 course 子能力；`/api/admin/courses` CRUD；前端 AdminCourses + courseApi。**MVP 边界**：课程暂未与实训任务/账套挂接（课程↔任务关联留后续），当前是独立的课程/班级台账。ArchUnit 7/7 不破（course 在 teaching 内）。

### ADR-015: S10 增强 C/F——SSE 流式用 POST+fetch 流（非 EventSource）+ ThreadLocal 跨线程透传；国产 provider 复用 OpenAI 兼容适配器

- **日期**：2026-06-17 ｜ **状态**：✅ 已采纳 ｜ **决策者**：S10 增强项（兑现 ADR-008 预留的 SSE/国产 provider）
- **背景**：S10 MVP+加固后推进增强项：C 流式打字机、F 国产模型。grill-me 遗留开放点之一=SSE 端点如何带 Bearer（query token vs header）。
- **方案对比**：(C1) 浏览器 `EventSource`（仅 GET、不能自定义头→须把 JWT 放 query，易泄漏进日志）vs **(C2) `fetch`+ReadableStream POST**（可带标准 Authorization 头 + body，手解析 SSE 帧）；(C3) 流式工作线程——新线程跑 agentic loop（CurrentContext 是 ThreadLocal 不跨线程）vs 请求线程内联（阻塞且无法增量 flush）。(F1) 每个国产厂商各写适配器 vs **(F2) 一个 OpenAI 兼容适配器 + 配 base-url/chat-path**（DashScope/DeepSeek/Kimi 均有 OpenAI 兼容端点）。
- **决策**：(C2) `POST /api/assistant/messages/stream` 返回 `SseEmitter`，前端 `fetch`+`getReader` 手解析 `event:`/`data:` 帧——Bearer 走标准头经 JwtAuthFilter 正常鉴权（解决 SSE 鉴权开放点）。(C3) 在控制器**请求线程捕获 `CurrentContext.get()`**，提交守护线程池后**重设 `CurrentContext.set(ctx)`+finally clear**（否则工作线程取不到租户/用户）。事件 delta/done/error；旁路：发送失败/客户端断开 quietly 吞掉不污染主流程。引擎加 `ask(...,Consumer<String> onDelta)` 重载，仅最终答回合走 `LlmClient.chatStream`，3 参版委托 4 参版（工具编排/护栏/token 累计零变化）；`AssistantServiceImpl.ask/askStream` 共用 `askInternal(onDelta)`。Mock `chatStream` 按 8 字定长切片多帧推出（SSE 真有增量、前端打字机有料、可单测）。(F2) `OpenAiCompatLlmClient`（`@ConditionalOnProperty provider=openai`），`buildBody/parseTurn` 抽静态纯方法可离线单测；function-calling tool_calls↔role=tool 配对；模型 id 取 LlmRequest.model。
- **理由**：fetch 流式让 SSE 复用既有 Bearer 鉴权、无需 query token；ThreadLocal 透传保证流式与非流式同一套租户/越权/配额裁决；OpenAI 兼容一个适配器覆盖主流国产模型，内网/合规只改 base-url——最小面积兑现双轨 SPI。上游真 token 级 SSE（Anthropic/OpenAI 真流）待 D 真 key 联调，当前 chatStream 默认整段+Mock 切片已让端到端打字机成立。
- **影响**：新增 `OpenAiCompatLlmClient`(+单测4)、`MockLlmClient.chatStream`(+单测1)、引擎流式重载(+单测1)；`AssistantController` 加 SSE 端点（finlab-assistant 已有 spring-webmvc，SseEmitter 可用）；前端 `assistant.ts` askStream + `ChatPanel` 逐字气泡。SecurityConfig 未改（/api/assistant/** 已认证即可）。**未验证项**：真 provider（anthropic/openai）未对真实 API 发请求（无 key）；SSE 浏览器实跑/E2E 待协调重启共享 8888（运行中实例早于 V14/SSE）。切国产：`finlab.assistant.provider=openai`+`openai.base-url=<厂商兼容端点>`+`openai.api-key=$KEY`+`model=<厂商模型 id>`。

### ADR-016: S10d 模型自助配置——多模型注册 + 密钥 AES-GCM 加密入库（主密钥走环境变量）+ 运行时按租户路由

- **日期**：2026-06-17 ｜ **状态**：✅ 已采纳 ｜ **决策者**：用户拍板（"前端编辑添加模型，密钥加密显示、后端加密保存以减少风险"）
- **背景**：S10 模型/厂商此前仅启动期配置文件/环境变量（`@ConditionalOnProperty` 选唯一 bean），管理界面只有开关/额度/审计。用户要在管理端**自助添加/切换模型**，并把密钥风险降到可接受。
- **方案对比**：密钥落地——(A) 仅环境变量(原红线)、UI 不碰 vs (B) 明文入库(违红线) vs **(C) AES-GCM 加密入库 + 主密钥走环境变量 + 永不回显明文**。provider 选择——(A) 维持启动期 @ConditionalOnProperty 单 bean vs **(B) 运行时按租户 active 模型路由**。归属——平台全局 vs **(B) 每租户**（承 assistant_config 范式 + "学校付费"）。
- **决策**：选 **C + 运行时路由 + 每租户**。①密钥红线**有意放宽为"密文入库"**：`AesGcmCipher`(AES-256-GCM，主密钥 `finlab.assistant.crypto-key` 走环境变量、SHA-256 规整为 256 位；随机 IV；未配置主密钥退化派生开发密钥+启动告警)；DB 存 `Base64(iv‖密文)`，视图只给 `keyConfigured`+掩码、**永不回显明文**；编辑时 apiKey 留空=保持原密钥。②`assistant_model`(V18，每租户多行、`is_active` 至多一个、软删+乐观锁)。`AssistantModelService` CRUD/activate + `resolveActive(tenantId)`→`ResolvedModel(provider,modelId,baseUrl,解密key)`，无行回退启动期 @Value 默认(保持既有 mock 行为)。③**运行时路由**：去掉 Anthropic/OpenAiCompat 的 `@ConditionalOnProperty`(降为工厂现 new 的普通类)，Mock 保留为普通 @Component；`LlmClientFactory.clientFor(ResolvedModel)` 按 provider 现建 client(不缓存密钥避串号)。`AssistantServiceImpl`/`TeacherAssistantServiceImpl` 不再注入单一 `LlmClient`+`@Value model`，改注入 `AssistantModelService`+`LlmClientFactory`，**每请求解析 client+模型 id**（引擎随之每请求现建，廉价）。④端点 `/api/admin/assistant/models`(复用 /api/admin/** RBAC)。
- **理由**：密文入库+主密钥环境变量在"可在 UI 自助配置"与"密钥不明文落库"间取平衡，掩码+留空保持避免明文回显；运行时路由是"界面能切模型"成立的前提（否则配置不生效=摆设）；每租户契合多校 SaaS 与各校自带 key。
- **影响**：新增 `assistant_model`(V18)、`AesGcmCipher`(+单测5)、`AssistantModel{PO,Mapper,Service,Impl,View,Request}`、`LlmClientFactory`、`ResolvedModel`；`AssistantServiceImpl`/`TeacherAssistantServiceImpl`/三适配器/Mock 重构；`AssistantModelIT` 5(加密入库不回显/解密路由/单 active/留空保持/租户隔离) 真库绿；ArchUnit 7/7 不破。**红线变更记录**：项目原"密钥严禁入库、仅环境变量"在此**经用户明确决策放宽为"密文入库 + 主密钥环境变量"**（见 project-memory 红线 9 注）。**未验证项**：真 provider 仍未对真实 API 发请求（无 key），运行时路由的真实联调随 D 里程碑。

### ADR-017: S7 纳税申报实训——能力长肉到 finlab-tax（外围域）；同一白盒引擎双用算标答+判分；缴款走 S1 凭证引擎命中现金流量红线

- **日期**：2026-06-17 ｜ **状态**：✅ 已采纳 ｜ **决策者**：用户 grill-me 5 问拍板（全部真实跑通、不做 demo；跳过 HTML demo 直进 Vue）
- **背景**：S7 纳税申报实训（增/所/个 算税→申报表→缴款→完税）。主白盒点=计税。体量大，参 S6 拆子切片。
- **方案对比 / 决策**（Q1–Q5）：
  - **Q1 切分**：拆 S7a–x，**先做增值税 S7a 最简闭环**（CIT/IIT 逐子切片加厚）。
  - **Q2 取数**：**双轨、先手工录入**（学生手填销项/进项；账上取数从 2221 明细自动归集留后续子切片）。
  - **Q3 口径**：**一般纳税人 + 小规模都做**，引擎按 `taxpayerType` 分两套——一般（销项−进项−上期留抵、多档税率、负差转期末留抵）/ 小规模（简易征收=销售额×征收率、不抵扣进项）。
  - **Q4 缴款**：**走 S1 凭证引擎** `AccountingService.postVoucher`（借 2221 应交税费 / 贷 1002 银行存款，金额=应纳税额）；触及现金类 1002 → 按 **ADR-013 现金流量强制红线**挂 **C06「支付的各项税费」**（impl 注入 `CatalogService` 按 code 解析 id）；缴款幂等（已缴款返回原凭证，守"已记账不可直改"）；应纳税额=0（留抵/无税）不缴款、停 DECLARED。
  - **Q5 模块归属**：**长肉到 finlab-tax**（外围域，已在父 POM/bootstrap 注册，**无需动父 POM**；区别于 S5/S6 当年为避并发把能力并入 accounting-core）。tax 只依赖 accounting-api（缴款/目录），**不碰 accounting-core/他域 infra**；ArchUnit **加规则8 `tax_is_outermost`**（只 tax 自身可依赖 tax）。
  - **默认项**：同一纯 Java 引擎 `VatCalculation` 双用（既算教师标答又算判分基准，零口径漂移）；`VatFilingGrading` **确定性逐环节加权 + 隔离连环错、AI 不计分**（承 ADR-009/012 红线，诊断留后续）；练习/考核双模式（考核不展示标答）；标答=引擎算+教师可覆盖。
- **理由**：白盒计税集中可审；引擎双用杜绝标答/判分漂移；缴款走凭证引擎坐实真实完税闭环+账账一致；长肉 finlab-tax 符合原始外围域边界、零父 POM churn。
- **影响**：Flyway **V21**（V18=assistant_model / V19=cost_wip / V20=aux_allocation 并发占用，顺延至 V21）；`finlab-tax` pom 加 mybatis-plus/spring-webmvc/jackson/junit；新增 domain(VatCalculation/VatFilingGrading)+契约(TaxService+DTO)+infra(5 PO/Mapper)+TaxServiceImpl+web(TaxController `/api/account-sets/{setId}/vat-tasks/**`，未改 SecurityConfig 走默认 /api/** 认证)；前端 `modules/tax`(裸 fetch)+`TaxWorkspace.vue`+路由 `/student/tax`+StudentHome 入口；术语见 ubiquitous-language §4。**并发教训（再现）**：ADR-016/TASK-031/V18-V20 同期被并发会话（S10d/S6 aux）占用，本切片回写前重读记忆顺延 ADR-017/TASK-032/V21。**未验证项**：Playwright `tax-closure` E2E 未实跑——运行中共享 8888 早于 V21/TaxController，**未单方重启**（守"重启需协调"，后端逻辑已被 TaxFilingIT 4/4 真库覆盖同 E2E 路径）。

### ADR-018: S8a 财务分析实训——新建独立外围域 finlab-analysis（S8a 仅依赖 finlab-common，反应堆隔离）；同一引擎双用算标答+判分；无过账

- **日期**：2026-06-17 ｜ **状态**：✅ 已采纳 ｜ **决策者**：用户 grill-me 4 问拍板（要求"做得更完美、学生能学到实操"，接受新模块的父 POM/bootstrap/ArchUnit churn）
- **背景**：S8 财务分析 + 分行业综合案例。S8a=财务报表比率分析。主白盒点弱（比率为灰盒展示口径），但用户要做**完整实训判分闭环**（非只读），且要"项目更完美"。需选模块归属，避让并发 S6(accounting-core)/S7(finlab-tax)。
- **方案对比 / 决策**（Q1–Q4）：
  - **Q1 切分**：拆 **S8a 财务分析**（先做）+ **S8b 分行业综合案例**（落 finlab-teaching 案例库，后续）。
  - **Q2 形态**：**完整实训判分闭环**（教师建题→学生填比率→确定性逐环节判分），同 S6/S7 范式；**非**只读展示。
  - **Q3 模块归属**：**新建独立模块 `finlab-analysis`**（外围域，财务分析+判分自成有界上下文，与 finlab-tax 平行）。关键设计：**S8a 手工录入轨只依赖 finlab-common**（Money/CurrentContext/BusinessException），**不依赖 accounting-api/core**——故 `mvn -pl finlab-analysis -am test` 只编译 common+analysis，**与 S6/S7 反应堆隔离**（账上取数 S8a-2 再加 accounting-api 依赖）。接受父 POM/bootstrap pom/ArchitectureTest 的 churn，并发期改前必重读。
  - **Q4 比率范围**：**四大类全做、分片**——S8a 覆盖**偿债/盈利/营运 11 个比率**（均可从本账套报表数据推出）；**发展能力**（需多期）折入 S8a-2。
  - **默认项**：同一纯 Java 引擎 `FinancialRatio` 双用（既算标答又算判分基准，零口径漂移，承 ADR-012/017）；`FinancialAnalysisGrading` **确定性逐比率加权 + 隔离连环错（compareTo 忽略 scale）、AI 不计分**；比率商 2 位 HALF_UP，**分母为 0 跳过**（不计入标答、不判分）；练习/考核双模式（考核不展示标答）。**财务分析无过账/缴款步骤**（区别于 S7 纳税，故 S8a 不需 accounting-api）。
- **理由**：独立模块=最干净的有界上下文（用户要"更完美"）；S8a 只依赖 common 使新模块与并发反应堆物理隔离（鱼与熊掌兼得：新模块但零 S6/S7 构建耦合）；引擎双用杜绝标答/判分漂移；比率灰盒但判分仍走确定性白盒可审。
- **影响**：Flyway **V27**（V26=tax_surtax 并发占用，顺延）；新增模块 `finlab-analysis`（pom 依赖 finlab-common + mybatis-plus/spring-webmvc/jackson/junit）；domain(FinancialRatio/FinancialAnalysisGrading)+契约(FinancialAnalysisService+DTO)+infra(3 PO/Mapper)+Impl+web(FinancialAnalysisController `/api/account-sets/{setId}/analysis-tasks/**`，自带轻量 IdResponse 因不依赖 accounting-api)；父 POM 注册 module+depMgmt；bootstrap pom 加依赖；**ArchitectureTest 加规则9 `analysis_is_outermost`（8→9）+ common 独立规则补 analysis**；前端 `modules/analysis`(裸 fetch)+`AnalysisWorkspace.vue`+路由 `/student/analysis`+StudentHome 入口；术语见 ubiquitous-language §8。**验证**：Playwright `analysis-closure` E2E **实跑绿 1/1**——起隔离实例（后端 8889+独立库 finlab_s8 Flyway 至 V27 + throwaway vite 5176，S10d 范式，不扰共享 8888/5173）；FinancialAnalysisIT 3/3 真库覆盖后端。
- **2026-06-17 续（S8a-2，承本 ADR 无新 ADR）**：①**发展能力** 4 比率（营收/净利润/总资产增长率+资本积累率），FinancialData/DTO/PO 加上期/期初对比项 + 向后兼容构造（缺省按 0、增长率分母 0 跳过）；V28 加 4 列；单测 11/IT 4；前端 15 比率分 4 类；analysis-closure E2E 15 比率隔离实跑绿。②**账上取数**（双轨第二轨）：**finlab-analysis 加 finlab-accounting-api 依赖**（仍守规则9 analysis_is_outermost）；白盒 `FinancialDataFromBooks` 按标准 COA 编码从 trialBalance/balanceSheet/incomeStatement 归集 10 报表项；`prefillFromBooks(setId,period)` 注入 ReportingService 只读不改账；`GET …/analysis-tasks/prefill`；FinancialDataFromBooksTest 3/IT 5；前端「账上取数建题」按钮。③**跨会话修复**：并发 S9a 加 poi-ooxml 5.3.0 需 commons-lang3 3.14+ 致 bootstrap 上下文 NoClassDefFound(ArrayFill) 阻塞全 IT → 父 POM dependencyManagement 加 `commons-lang3:3.14.0` 覆盖 BOM。**剩余 S8**：S8b 分行业综合案例（落 finlab-teaching）；VAT 销项/进项账上取数需扩 COA 子科目（留专项）。

### ADR-019: S9a 报表导出——归 bootstrap `com.finlab.report`，只经 accounting-api 取数 + POI 序列化（承 ADR-010 审计范式）；金额数值单元格

- **日期**：2026-06-17 ｜ **状态**：✅ 已采纳 ｜ **决策者**：用户 grill-me 4 问拍板（要求全部真实跑通、不做 demo）
- **背景**：S9 收官切片启动，第一子切片 S9a 报表导出。需选「在哪生成、什么格式、导出代码归属哪个模块」。
- **方案对比 / 决策**（Q1–Q4）：
  - **Q1 S9 切分**：拆 S9a–e，排序 **报表导出→防作弊→压测→界面→部署**（从最具体可端到端验收起步，风险递增）。
  - **Q2 生成方/格式**：**后端 Apache POI → xlsx**（口径唯一权威、与 BigDecimal 红线一致；老师可直接打开/存档）；**PDF 暂不做**（排版/中文字体/分页成本高，xlsx 够用）。
  - **Q3 范围**：全套核算账表——科目余额表/资产负债表/利润表/现金流量表/明细账/辅助账（成绩统计导出留 S9a-2）。
  - **Q4 打包形态**：**单报表按需导出 + 全套多 sheet 打包，两端都做**。
  - **归属（技术决策，非用户问）**：导出/POI 序列化属**基础设施**，**不污染 accounting-core 领域**。镜像 `com.finlab.audit`（ADR-010）范式，新建 `finlab-bootstrap` 内 `com.finlab.report`（`ReportExportService`+`ReportExportController`），**只经 `accounting-api` 的 `ReportingService` 公开接口取数**（不碰 core/infra）；POI 依赖（`poi-ooxml` 5.3.0）**只进 bootstrap pom**。
- **理由**：报表数据全在 accounting-core 已算好、口径权威，后端序列化杜绝前端口径漂移；POI 是重序列化基础设施，隔离在 bootstrap 使 **accounting-core 零改、ArchUnit 零 churn**（bootstrap 是装配模块本就可依赖全部）；复用 ReportingService 公开接口符合 ADR-002/006/010 边界。
- **影响**：bootstrap pom 加 `poi-ooxml 5.3.0`（非 Spring Boot BOM 管理，显式版本）；新增 `com.finlab.report.{ReportExportService,ReportExportController}` + `ReportExportServiceTest`(5，POI 回读灰盒)；端点 `/api/account-sets/{setId}/reports/export[?report=][/workbook]`（落既有 /api/account-sets/** 仅认证，租户隔离由 CurrentContext）；中文文件名 RFC 5987 `filename*=UTF-8''`。**金额写 Excel 数值单元格**：`Money.value().doubleValue()` **仅用于展示序列化、非金额计算**（Money 已 2dp HALF_UP，cell 再挂 `#,##0.00` 数字格式）——**不违"严禁 float/double 参与金额计算"红线**（红线针对计算，此处是展示输出，且保持 Excel 可求和优于写成文本）。前端 `accounting.ts` 裸 fetch blob 下载（导出端点未纳入生成 SDK，避重生成 churn）。**未验证项**：浏览器下载 E2E 待隔离实例实跑（共享 8888 运行实例无此新 Controller，守"重启需协调"未单方重启；后端由 ReportExportServiceTest 灰盒覆盖）。

### ADR-020: S9b 防作弊——考核提交后账套 LOCKED 终态（后端强制）；锁定归 accounting-core、training 经 accounting-api 调用 lock

- **日期**：2026-06-17 ｜ **状态**：✅ 已采纳 ｜ **决策者**：用户 grill-me 拍板（锁定先做，时间窗口拆 S9b-2）
- **背景**：S9b 防作弊加固。勘察发现现有防作弊已不弱（助教考核全禁+交卷解锁标答、越权防护、关键操作审计、mode/status 服务端派生），但有**真·安全漏洞**：考核模式提交判分后，后端无状态锁定——学生可交卷看判分结论（哪科错）→改凭证→重交刷分。涉判分完整性，白盒红线级。
- **方案对比 / 决策**：
  - **Q1 范围**：拆 **S9b 锁定（先做）** + **S9b-2 任务时间窗口**（建表+UI+超时校验，体量大单列）。
  - **锁定载体**：(A) 账套加 `locked` 布尔列（要 Flyway 迁移）vs **(B) 复用既有 `account_set.status`，加 `LOCKED` 终态**（无迁移）。选 **B**——status 已有 BUILDING/ACTIVE/CLOSED，加 LOCKED 与既有 CLOSED→PERIOD_CLOSED 守卫同构，零迁移、零并发 Flyway 撞号风险。
  - **锁定归属与依赖方向**：凭证写入走 accounting-core 的 postVoucher，accounting-core **不能依赖 training**（方向反）。故 `accounting-api` 加 `AccountSetService.lock(setId)`，accounting-core 实现并在 `postVoucher` 自我强制（`LOCKED`→`EXAM_TASK_LOCKED`，守卫置于借贷平衡校验之前，反记账/红冲同走 postVoucher 一并拦截）；**training（→ accounting-api）在考核交卷判分后调用 lock**，方向正确不反向（呼应 ADR-002）。
  - **重复提交**：training `submitTask` 考核模式 `SUBMITTED/GRADED` 状态再交 → `EXAM_TASK_LOCKED`。**练习模式不锁**（订正重做是练习的预期能力）。
  - **前端**：仅呈现（examLocked 提示+隐藏 VoucherEntry），拦截在后端。
- **理由**：复用 status 零迁移最省且与既有 CLOSED 守卫一致；锁定逻辑在 accounting-core 自治、training 经公开接口触发，守依赖方向；单一写入口 postVoucher 一处守卫即全拦截（含红冲）；练习/考核差异化锁定符合教学语义。
- **影响**：`AccountSetService.lock`（**接口新增方法→所有实现者须补**：AccountSetServiceImpl 真实现 + 测试 stub `AssistantToolGatewayTest.FakeAccountSet` no-op）；`postVoucher`+`submitTask` 各加守卫；错误码 `EXAM_TASK_LOCKED`；前端 examLocked。**无 Flyway 迁移**。**测试**：TrainingServiceIT +2 真库用例（考核锁定禁重记账/禁重交、练习可重交）3/3 绿、ArchUnit 9/9 零回归。**未验证项**：浏览器 E2E 待隔离实跑（共享 8888 实例无 lock 逻辑，守"重启需协调"；后端 IT 真库已覆盖）。**剩余 S9b-2**：任务开放/截止时间窗口 + 考试时长 + 后端超时强制提交（建表 V29+教师发布 UI）。

### ADR-022: S8b 分行业综合案例——综合实训编排器放 bootstrap `com.finlab.capstone`，只调各域公开接口；联动判分先会计环节

- **日期**：2026-06-17 ｜ **状态**：✅ 已采纳（S8b-1 落地）｜ **决策者**：用户 grill-me 4 问拍板（spec.md）。ADR 号：020=S9b、021=S9b-2(TASK-046 占)，本切片顺延 **022**。
- **背景**：S8b 要做「分行业整月综合业务包」——学生在一个行业账套走 建账→记账→报表→纳税→财务分析 全链路，系统**联动判分**（会计+税+分析合成总分）。难点：S8a/S7 已把 `analysis`/`tax` 设为最外围域（ArchUnit `analysis_is_outermost`/`tax_is_outermost`），但联动判分必须有组件同时编排 training/grading/tax/analysis → 必然依赖 tax/analysis，与两规则冲突。
- **方案对比 / 决策**：
  - **编排器归属**：(A) 新建 finlab-capstone 业务模块（要改父 POM、并发期高 churn、且依赖多域破最外围规则）vs **(B) 放 `bootstrap` 的 `com.finlab.capstone` 包**（复用 ADR-010 审计 / ADR-019 报表导出"跨切面编排放 bootstrap"范式）。选 **B**——bootstrap 本就在 classpath 持有全部域，调它们的**公开接口**编排即可，**零父 POM churn、并发友好**。
  - **会计标准答案不另存**：综合案例的会计判分基准复用 teaching 的 `training_case`/`case_standard_line`（`capstone_case.teaching_case_id` 引用），`createComprehensiveCase` 底层走 `teaching.createCase`、发布走 `teaching.publishCase`、判分走 `grading.getResult`（S2/S4 现成），不重复造判分。
  - **ArchUnit**：S8b-1 capstone 仅依赖 teaching/grading/accounting-api（**非最外围域，合法**），先加**规则10 `capstone_is_outermost`**（无人可依赖 capstone）。S8b-2 联动 tax/analysis 时再放宽规则8/9 加 `com.finlab.capstone..` 例外。**仍守**：capstone 只调各域**公开接口**，不碰任何域 `.infra`/`.domain`/`.core`。
  - **行业无关**：`capstone_case.industry` 为字段（MANUFACTURING/COMMERCE/SERVICE/…）；建账走既有 account_set + COA 模板。其他行业补 COA 模板留专项，不阻塞（工业先跑通）。
  - **联动判分口径**：综合分 = 会计×w1 + 税×w2 + 分析×w3（w 和=1，案例可配，默认 50/25/25）。各子分由**各域既有确定性引擎**算（会计=期末余额比对、税=VatFilingGrading、分析=FinancialAnalysisGrading），**AI 不计分**（承红线）。S8b-1 仅会计环节生效，综合分=会计分（税/分析为 null，权重归一到已实现环节）。
  - **数据建模简化**：S8b-1 **不建 `capstone_submission` 持久表**——综合成绩按需从 grading 判分结果实时合成（`compositeScore(caseId, studentTaskId)`），无重复落库。待 S8b-2 三域联动若需快照再评估建表。
- **理由**：编排放 bootstrap 是本仓已三次验证的范式（audit/report/capstone），最省且不破模块物理边界；复用 teaching/grading 判分链零口径漂移；先加最外围规则、联动时再定向放宽，使 ArchUnit 始终是收紧态而非一次性开口。
- **影响**：新增 `com.finlab.capstone.{CapstoneService,CapstoneController,CapstoneSeeder,CapstoneCasePO/Mapper,CapstoneBusinessEventPO/Mapper}` + `CapstoneIT`；Flyway **V29__capstone.sql**（capstone_case/capstone_business_event 两表，含 tenantId+审计+乐观锁+软删；seed_key 幂等唯一键）；ArchitectureTest +规则10（10/10）；种子 `CapstoneSeeder` **默认关闭**（`finlab.capstone.seed-on-startup=true` 才跑，避免 @SpringBootTest 给共享 teaching 表插案例污染并发 IT 计数）；前端 `modules/capstone`(裸 fetch)+`CapstoneWorkspace.vue`(案例库→业务事件清单→发布并进会计工作区→综合成绩看板)+路由+学生首页入口。**测试**：CapstoneIT 1/1 真 MySQL（建工业品种法案例→发布会计环节→学生建账+8 笔做账→S2 判分 100→综合成绩 100）、ArchUnit 10/10、前端 vite build 绿。**未验证项**：浏览器 E2E 待隔离实跑（共享 8888 实例无 capstone 表/Controller，守"重启需协调"；后端 IT 真库已覆盖全链路）。**剩余 S8b**：S8b-2 联动税+分析（放宽 outermost）；S8b-3 教师综合案例 CRUD + 商业/服务业业务包。
- **2026-06-18 跟进（S8b-2 三域联动判分落地，承本 ADR，不另立）**：
  - **联动合成口径**：综合分 = `Σ(各环节子分×环节权重) ÷ Σ已完成环节权重`（**按已完成环节权重归一**，未做环节不计入分母、不拉低；只做会计也能先看会计分）。各子分由各域**既有确定性引擎**算（会计=grading 期末余额比对、税=VatFilingGrading、分析=FinancialAnalysisGrading），编排器**只读不重算、AI 不计分**（守红线）。
  - **得分读取方式（关键决策）**：税/分析子分由编排器按 **accountSetId+案例期间服务端权威读取**该域最新 submission 的 score——`TaxService.latestVatScore(accountSetId,period)` / `FinancialAnalysisService.latestAnalysisScore(accountSetId,period)`（两域 submission 已落 score，加只读 getter 即可，未做返回 null）。学生在既有 TaxWorkspace/AnalysisWorkspace 对**同一账套**做完即被合成，**前端只传 accountSetId（指针）不传分**——杜绝刷分。**仍不建 capstone_submission 表**（延续本 ADR「按需实时合成」），不增持久化。
  - **ArchUnit 放宽（本 ADR 预留兑现）**：规则8 `tax_is_outermost`/规则9 `analysis_is_outermost` 的允许依赖方各加 `com.finlab.capstone..`——capstone 经 `TaxService`/`FinancialAnalysisService` **公开接口**读分合法；**仍守** capstone 不碰 tax/analysis 的 `.infra`/`.domain`。规则10 capstone_is_outermost 不变。
  - **理由**：服务端按账套+期间读真分使联动判分权威、防刷分；复用既有工作区不重造录入页；归一口径让「分阶段完成」也能给分，贴教学。
  - **影响**：`TaxService`/`FinancialAnalysisService` +只读 getter（接口加方法→impl 实现，无 test fake 实现这两接口故无连带修复，全反应堆 test-compile 验证）；`CapstoneService` 注入 tax/analysis + `compositeScore(+accountSetId)` 三域合成（`CompositeScoreView.taxScore/analysisScore` Integer→BigDecimal）；`CapstoneController` score +accountSetId 参；ArchitectureTest 规则8/9 放宽。**测试**：CapstoneIT 1/1 真库（三域：会计100+税100+分析漏填<100→加权归一手算校验、且<100）、ArchUnit 10/10 零回归、tax33/analysis14 单测绿、前端 build 绿。**S8 主体（S8a+S8b-1+S8b-2）闭环**。

### ADR-021: S9b-2 任务时间窗口——training_task 加 开放/截止/时长（V30，均可空向后兼容）；startTask 首次开始强制窗口；超时硬截止拆 S9b-3

- **日期**：2026-06-17 ｜ **状态**：✅ 已采纳 ｜ **决策者**：承 S9b grill-me（锁定先做、时间窗口拆子切片）
- **背景**：S9b 账套锁定（ADR-020）堵住「交卷后改凭证刷分」后，做时间窗口——教师可设任务开放/截止时间 + 考核时长，防超期作答。原考核时长硬编码前端 45min、任务无开放/截止控制。
- **方案对比 / 决策**：
  - **建模**：`training_task` 加 `open_at/close_at/duration_minutes`（**V30**，V29=capstone 并发 S8b 已占顺延），**三列全可空**（null=无约束/前端默认）。`PublishTaskRequest`/`StudentTaskView` 加字段，**PublishTaskRequest 保留 5 参向后兼容构造**（旧调用 TeachingServiceImpl/各 IT 零改，Jackson 用 8 参 canonical 反序列化），StudentTaskView 加 durationMinutes 供学生端倒计时读真值。
  - **强制点**：`startTask` **仅首次开始**校验窗口——`now<openAt`→`TASK_NOT_OPEN`、`now>closeAt`→`TASK_CLOSED`；**续做（已建账套）豁免**（避免开考后到截止时间无法继续已开始的考试）。
  - **前端**：training.ts `publishTask` **转裸 fetch** 接收窗口字段（训练 DTO 加字段未走 SDK 重生成、避免并发期 churn，承 tax/cost/assistant 范式；其余 training 调用仍走 SDK，因后端加字段对旧 SDK 类型无破坏）；TeacherTasks 发布弹窗加 datetime-picker（开放/截止，value-format=ISO LocalDateTime）+ 考核时长 input-number（仅 EXAM 显示）。
- **理由**：可空列向后兼容、零数据迁移风险；首次开始校验是窗口的真实语义（续做豁免防误伤）；裸 fetch 避免并发期（S8b capstone 活跃）重生成 openapi.yaml/SDK 的 churn。
- **影响**：V30；`finlab-training` DTO/PO/Impl 改；`TrainingServiceIT` +窗口用例（开放前 TASK_NOT_OPEN/截止后 TASK_CLOSED/窗口内可开始且 duration 透出）；前端 training.ts + TeacherTasks.vue。**测试**：mvn test BUILD SUCCESS/ArchUnit 9/9、TrainingServiceIT 4/4 真 MySQL（Flyway 至 V30）、pnpm build 绿。**有意未做（honest）**：①**后端超时硬截止**（学生不主动交、过点仍可改凭证）需定时任务 sweep 或写路径注入 deadline（跨模块），**拆 S9b-3**；当前=前端倒计时自动交 + S9b 交卷锁定覆盖正常路径。②**学生端倒计时读真 durationMinutes**——StudentTaskView 已带，但 listStudentTasks 仍走 SDK（类型无新字段），Workspace 暂仍 45min 默认；待 SDK 重生成或该调用转裸 fetch 接通（EXAM 硬截止既缓，倒计时纯 UX 非安全）。E2E 待隔离实跑（共享 8888 无 V30/窗口逻辑，守"重启需协调"，后端 IT 真库覆盖）。

### ADR-023: S9b-3 考核超时硬截止——@EnableScheduling + 门控定时扫描，经 TrainingService 代理自动交卷锁账套（默认关闭避 IT 干扰）

- **日期**：2026-06-17 ｜ **状态**：✅ 已采纳 ｜ **决策者**：承 S9b/S9b-2（补 ADR-021 显式留的「后端超时硬截止」缺口）
- **背景**：S9b-2 任务时间窗口只在 startTask 强制开放/截止；考核时长靠前端倒计时自动交。**绕过前端者（禁 JS/不交）过点仍可改凭证刷分**。需服务端兜底。
- **方案对比**：(A) 在 postVoucher 注入 deadline 校验——但 accounting-core **不能依赖 training**（依赖方向，ADR-002），拿不到任务时长；(B) **定时扫描 + 复用 S9b 账套锁定做执行器**——超时即自动交卷判分，submitTask 内部 EXAM 判分后 lock 账套，postVoucher 随即被既有 LOCKED 守卫拦截。
- **决策**：选 **B**。①只读 `TrainingService.findExpiredExamAnswers()` 扫 IN_PROGRESS 的 EXAM(含 durationMinutes) 且 startedAt+duration<now。②`ExamTimeoutScheduler`（bootstrap `com.finlab.schedule`）`@Scheduled` 逐条**经 TrainingService 代理**调 submitTask——**非自调用**故每条独立事务（避 self-invocation 事务失效坑）；后台线程**按各作答 tenantId/studentId 设 CurrentContext 再调**（否则 grade 误用回退租户 1）；单条 try/catch 不阻塞其余（旁路非阻塞，承 ADR-008）。③`@EnableScheduling`。④**门控默认关闭**：`@ConditionalOnProperty(finlab.training.exam-sweep.enabled=true)`，application.yml 默认 false → @SpringBootTest 读本文件→定时器不启动、不扰并发 IT（**承 CapstoneSeeder 同类教训**）；application-dev.yml 置 true 给本机 8888 dev profile 实例，生产用 env。
- **理由**：复用既有锁定做执行器最省（不新建机制、不破依赖方向）；代理调用拿正确事务边界；门控默认关闭是本仓既证的 IT 安全范式；旁路保主流程。截断粒度=fixedDelay（默认 60s，可调）。
- **影响**：`finlab-training` 加 ExpiredExam/findExpiredExamAnswers；bootstrap 加 @EnableScheduling + ExamTimeoutScheduler + application(-dev).yml 配置；TrainingServiceIT +超时用例（回拨 startedAt 模拟）。**测试**：mvn test BUILD SUCCESS/ArchUnit 10/10、TrainingServiceIT 5/5 真 MySQL。**S9 防作弊三层闭环**：交卷锁定(ADR-020)+时间窗口(ADR-021)+超时硬截止(本 ADR)。**未做**：学生端倒计时读真 durationMinutes（StudentTaskView 已带，listStudentTasks 仍走 SDK，待重生成/转裸 fetch，纯 UX）；E2E 隔离实跑待（后端 IT 真库覆盖）。

### ADR-024: S9c 整班并发压测——自包含并发正确性 IT（CI 权威）+ k6 吞吐脚本（运维按需），两层互补

- **日期**：2026-06-17 ｜ **状态**：✅ 已采纳 ｜ **决策者**：用户 grill-me Q1 拍板
- **背景**：S9 收官「整班并发压测」。本仓测试基建=Testcontainers（CI 无常驻服务器），共享 8888「重启需协调」。"压测"可指并发正确性，也可指吞吐基准，二者工具/产物/能否入 CI 都不同。
- **方案对比**：(A) 仅并发正确性 IT（CI 可跑，验隔离/幂等/无丢失更新，不出吞吐数字）/ (B) 仅 k6/JMeter 打活实例（出吞吐/延迟，需隔离实例+不入 CI，不验正确性）/ **(C) 两层互补**。
- **决策**：选 **C**。①**并发正确性=权威层**，`ClassConcurrencyIT`（Testcontainers 真 MySQL，入 CI）：CountDownLatch 同开闸 20 生跑闭环→全员满分+独立账套（隔离/无丢失更新）；同生并发重交→结果单一稳定（幂等完整性）。②**吞吐基准=运维层**，`deploy/loadtest/class-closure.k6.js`+README：ramping-vus 压只读闭环出 QPS/p95/错误率、阈值化；打活实例（隔离实例，不入 CI）；写路径扩展需预置独立账号+账套（README 指引，用 PRACTICE 避 S9b 锁定）。
- **理由**：正确性必须可复现且入 CI 防回归→自包含 IT 最合本仓基建；吞吐依赖真实机房规格、需活实例→脚本交运维，硬塞 CI 既不稳又违"重启需协调"。两层各司其职。
- **影响**：新增 `com.finlab.concurrency.ClassConcurrencyIT`（2 用例真库绿）+ `deploy/loadtest/{class-closure.k6.js,README.md}`；**无生产代码改动**（验证性切片）。**结论：现有闭环在整班并发下账套隔离/无丢失更新/提交幂等均成立，无需加锁改造**。后续真实容量目标由学院机房规格定，k6 产数字供扩容依据；分布式限流待 Redis（ADR-008/011）。

### ADR-025: S9e 部署上线——补 application-prod.yml + docker-compose 内网互联（仅 web 暴露主机端口）做实一键拉起

- **日期**：2026-06-17 ｜ **状态**：✅ 已采纳 ｜ **决策者**：S9e（收官切片）
- **背景**：S0 deploy 骨架（compose+Dockerfile+nginx）从未跑通：compose 设 prod profile 但**无 application-prod.yml**，application.yml 默认 dev、无 datasource→prod 必失败；且本机 8080 在 Windows 保留段、3306 被本地 MySQL 占用，骨架的 8080:8080 / 3306 主机映射会冲突。
- **方案对比 / 决策**：
  - **prod 配置**：新建 `application-prod.yml`——datasource 连容器 mysql 服务（DB_URL/DB_USER/DB_PASSWORD 走 env）+Flyway 自动迁 V1..V30+exam-sweep 默认开；密钥继承 application.yml 的 `${ENV:default}` 经 .env 覆盖（红线：勿用 dev 默认）。
  - **端口拓扑**：(A) 沿用骨架映射 api:8080/mysql:3306 到主机（本机冲突）vs **(B) 仅 web 暴露主机端口 `${WEB_PORT:-8088}→80`，mysql/redis/api 只走 compose 内网**，nginx 内网反代 api:8080。选 B——自包含、零主机端口冲突；api 调试口留注释备用。
  - **启动顺序**：mysql healthcheck + api `depends_on: service_healthy`，避免首启连不上库。
  - **构建健壮性**：Dockerfile.web 用 npmmirror+放宽超时（坑6）；根 .dockerignore 裁上下文。
- **理由**：补 prod profile 是「prod 能启动」的前提；内网互联绕开本机保留/占用端口、且更接近单机自包含部署；healthcheck 解决首启时序；镜像源/裁上下文让构建可复现。
- **影响**：新增 application-prod.yml + deploy/{docker-compose.yml 重写, Dockerfile.web, .env.example, README.md} + 根 .dockerignore。**验证**：`docker compose config` 退出码 0（编排正确）；**完整 build/up 留运维**（多分钟联网构建，README 给一键命令；fat jar 本身 mvn package 已验）。生产机无端口冲突可直接映射 api/mysql（compose 已参数化）。**S9 主体全部完成**（S9a–S9e），S9a-2 成绩导出为可选增量。

### ADR-026: S11 教学组织闭环——出纳/成本/纳税 教师发布判分并轨，编排器放 bootstrap `com.finlab.assignment`，不并入/不改 training

- **日期**：2026-06-18 ｜ **状态**：✅ 已采纳（S11-1 落地）｜ **决策者**：承 S0-S7 演示未落地审计，用户拍板「B 方案」
- **背景**：S0-S7 审计确认主体真实，但**真缺口**=S5 出纳/S6 成本/S7 纳税只有学生自助跑固定样例(白盒引擎都真),**教师无法指派、得分不进统一成绩册**(对比 S2 会计有完整 教师发布→学生待做→判分→看板 闭环)。要补这三域的教学组织闭环。
- **方案对比 / 决策**：
  - **是否并入 training_task**：(A) 给 training_task 加 type 分派判分 vs **(B) 新建 `com.finlab.assignment` 编排器(bootstrap)**。选 **B**——training 的 `submitTask` 只会计期末余额判分,成本/纳税/出纳判分引擎不同;并入会让 **training 反向依赖 tax/cost/accounting-core 破坏依赖方向**;且 **training 域正被 S9b-2/b-3 并发改、现在动必撞车**。B 复用 capstone(ADR-022)/report(ADR-019)/audit(ADR-010)「跨切面编排放 bootstrap、只调各域公开接口」范式,**零 training 改动、零并发撞车、各域自判分守边界**。
  - **得分并轨方式**：编排器按 **account_set_id+period 服务端只读读取**各域确定性引擎最新得分(复用 `TaxService.latestVatScore` 式 getter;成本/出纳 S11-2/3 补同款),**前端不传分防刷分**(承 S8b-2);**不存 score 列、按需实时取**(承 capstone),状态 NOT_STARTED/IN_PROGRESS/GRADED 派生。
  - **数据模型**：`assignment`(domain/title/period/mode/industry/params_json + 审计+软删) + `assignment_submission`(assignment_id/student_id/account_set_id/domain_task_id/status,uk(assignment,student) 幂等)=成绩册。V31。
  - **域分派**：编排器 startAssignment 按 domain 建账套(accounting-api createAccountSet+期初+activate)+建域任务(createVatTask 等);S11-1 仅 TAX,COST/CASHIER 拆 S11-2/3。
  - **ArchUnit**：+规则11 `assignment_is_outermost`;规则8 tax 加 `com.finlab.assignment..` 例外(经公开接口读分合法,仍不碰 tax.infra/domain)。
  - **教师/学生分权**：发布/看板挂 `/api/teaching/assignments`(ROLE_TEACHER 门控,承 TASK-040/S8b-3);学生指派/开始挂 `/api/assignments`(CurrentContext.requireUserId 堵越权)。
- **理由**：bootstrap 编排是本仓四次验证的范式(audit/report/capstone/assignment);避开并发热点 training;各域自判分守边界;读分并轨防刷分守判分红线。
- **影响**：新增 `com.finlab.assignment`(AssignmentService + 2 PO/Mapper + teacher/student 2 controller) + V31 两表 + ArchUnit 规则11/规则8 例外。**测试**：AssignmentIT **2/2 真 MySQL**(增值税全链路:发布→指派→开始建账建任务+幂等→申报100→看板/学生列表并轨;软删排除)、ArchUnit **11/11** 零回归、全反应堆 test-compile 绿。**未做(分子切片)**：S11-1 前端(教师发布页/学生「我的作业」/TaxWorkspace 接指派);S11-2 成本/S11-3 出纳(各补域得分 getter + 编排分支);S11-4 前端并轨收口 + E2E。**错误码**：ASSIGNMENT_DOMAIN_UNSUPPORTED/ASSIGNMENT_NOT_FOUND/ASSIGNMENT_PARAMS_MISSING/INVALID。

### ADR-027: Spring Boot 3.2.5→3.5.11 + MyBatis-Plus 3.5.7→3.5.14 升级（消 EOL 告警）；移除 commons-lang3 覆盖

- **日期**：2026-06-18 ｜ **状态**：✅ 已采纳 ｜ **决策者**：用户拍板（IDE「问题」面板大量重复告警排查，选「真升级版本」而非静音）
- **背景**：VS Code Spring Boot 扩展在**每个 pom.xml** 报 `BOOT_VERSION_VALIDATION_CODE`（OSS 支持 2024-12-31 止 / 商业支持 2025-12-31 止），根因=父 POM 一处声明 `spring-boot-starter-parent 3.2.5`（已 EOL），10 个子模块继承→同一告警 ×3 重复刷屏。
- **方案对比 / 决策**：(A) settings.json 设 `spring-boot.ls.problem.boot-version-validation.*=IGNORE` 静音 vs **(B) 真升级到受支持版本**。选 **B**。目标版本=**本机 ~/.m2 已缓存的 SB 3.5.11 + MyBatis-Plus starter 3.5.14**（已知兼容对，且离线可构建，不赌网络）。MyBatis-Plus 必须从 3.5.7 同步升（3.5.7 早于 SB 3.4/3.5 支持）；3.5.14 适配 SB 3.5.x。**移除** 父 POM 的 `commons-lang3:3.14.0` 覆盖——原为补 SB 3.2.5 BOM 锁 3.13（坑#8），SB 3.5.x BOM 自带 3.17.0（≥3.14 满足 POI ArrayFill）。
- **理由**：升级是真修复（清 EOL 安全/维护隐患）而非藏告警；选缓存版本保证离线可验证；同步 MyBatis-Plus 避运行期 autoconfigure 不兼容。
- **影响**：父 POM `spring-boot-starter-parent` 3.5.11 + 8 子 POM mybatis-plus 3.5.14 + 删 commons-lang3 覆盖。**验证**：`mvn test` 全反应堆 **BUILD SUCCESS**（单测+ArchUnit 11/11，含 bootstrap POI ReportExportServiceTest 证 commons-lang3 3.17 可用）；Testcontainers IT **AccountingPersistenceIT 2/2 + AccountSetServiceIT 3/3 + RestApiIT 2/2 真 MySQL 绿**（MyBatis-Plus 3.5.14 + Flyway 运行期兼容）。**新坑#10**：SB 升级连带 Testcontainers 升级→需 `testcontainers/ryuk:0.12.0`，本机离线只缓存 0.6.0，跑 IT 须 `TESTCONTAINERS_RYUK_DISABLED=true` 或联网拉镜像。**附带**：`.vscode/settings.json` null 分析关（消大量 @NonNull 噪音）、`apps/web/tsconfig.json` 删 baseUrl（消 TS7.0 弃用告警，`@/*` 别名改 `./src/*` 等价）。**未覆盖**：未跑全部 31 个 IT（同 Testcontainers 基建路径，业务逻辑已被单测覆盖）；3.5.15 是更新补丁（IDE info 级，非告警），未缓存故停在 3.5.11。
