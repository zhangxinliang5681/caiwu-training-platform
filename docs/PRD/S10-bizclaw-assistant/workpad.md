# S10 · BizClaw 智能助教 — workpad（中断续跑用）

> 会话中断时记录卡在第几步，下次会话读此文件续跑。12 步流程见 CLAUDE.md §4。

## 当前状态：S10a 后端地基进行中（用户选 A：后端先行）

| 步 | 动作 | 状态 |
|----|------|------|
| 1 | grill-me 审讯 → spec.md + 模块影响清单 + 焦点清单 | ✅ 2026-06-16（spec.md 已落，6 轮审讯锁定全部边界） |
| 2 | 单页 HTML demo | ⏭ **跳过**（用户直接决策，直接进 Vue） |
| 3 | 客户签字 | ⏭ **跳过**（用户自己拍板签字） |
| 7a | **finlab-assistant 模块骨架 + AssistantPolicy 白盒 TDD** | ✅ 2026-06-16（见下） |
| 7b | LlmClient SPI + agentic loop 引擎（白盒）+ 脚本化 Mock | ✅ 2026-06-16（见下） |
| 7c | AssistantTools 工具集（映射他域只读服务，强制 CurrentContext） | ✅ 2026-06-16（见下） |
| 7d | AssistantService 编排（policy 裁决 → 组工具 → LlmClient → 落库）+ 失败记录 + 幂等 | ✅ 2026-06-16（见下） |
| 6 | 数据库建模（**V12**__assistant.sql：conversation/message；config 留 S10c） | ✅ 2026-06-16 |
| 5 | web 控制器 + ArchUnit assistant 断言（SecurityConfig 无需改；SSE/OpenAPI 见下） | ✅ 2026-06-16（见下；SSE+OpenAPI 待） |
| 4 | Vue 原型：modules/assistant + ChatPanel + 学生工作区抽屉（教师面板 S10b） | ✅ 2026-06-16（见下） |
| 8 | 类型同步（OpenApiExportIT + regen SDK） | ⬜（并发 SDK 高频改，临前端前再做） |
| 9 | 联调（关 Mock，真模型 provider 配置） | ⬜ |
| 10 | E2E（四条端到端真跑通 + 截图） | ⬜ |
| 11 | 系统设计 + 客户对齐复核（10 问） | ⬜ |
| 12 | Act（task-history + decisions-log 更新） | ⬜ |

## 已锁定的关键决策（不可违，详见 spec.md §二）
1. 考核全禁；练习 + 交卷后可用；标准答案工具交卷后才解锁（学生侧）。
2. Tool-calling 架构，工具白名单 = AssistantPolicy 按 角色×模式×状态 裁决（服务端）。
3. 工具强制带 CurrentContext（学生只读自己当前账套）。
4. hintLevel 教师逐题设；AI 标准答案永远只是草稿、教师手动保存才生效。
5. AI 旁路、绝不阻塞主流程；失败落记录+提示；额度/并发管理员配；幂等去重。
6. 双轨可切换 provider（LlmClient SPI，密钥走环境变量）。
7. 概念答疑 MVP 用模型自身知识+prompt 约束；知识库二期。
8. 会话持久留存；学生可看不可删；教师/管理员可查任意学生。

## 待 step5/6 细化的开放点
- `assistant_config` 是独立表还是并入现有配置；额度维度（每人每日 / 每任务）最终口径。
- 国产 provider 具体选型（DashScope/DeepSeek/Kimi）——按部署网络在 step9 联调前定。
- SSE 端点鉴权（Bearer 在 SSE 连接如何带——query token vs header）。

## 里程碑
S10a 地基+学生答疑 → S10b 教师助手 → S10c 加固（见 spec.md §八）。

## 7a 落地记录（2026-06-16）
- 新增最外围模块 `finlab-assistant`（pom 暂只依赖 finlab-common + junit；父 pom 已注册 module + depMgmt，位置在 teaching 之后 bootstrap 之前）。
- 纯领域（com.finlab.assistant.domain，无 Spring/DB，可白盒审）：`AskerRole` / `HintLevel` / `AssistantTool`（5 工具）/ `AssistantContext`（mode/status 用 String 对齐 training 存储口径，解耦）/ `AssistantDecision` / **`AssistantPolicy`**（防作弊裁决）。
- `AssistantPolicyTest` **8 例全绿**：考核进行中全禁 / 考核未开始也禁 / 练习可用不含标准答案 / 练习交卷后解锁 / 考核交卷后解锁 / 纯概念空工具 / 教师全权(null档位默认STANDARD) / 管理员仅概念。
- **全反应堆 `mvn test` BUILD SUCCESS，ArchitectureTest 6/6 仍绿**（assistant 只依赖 common，未破坏边界）。单测矩阵：acc4+iam5+grading4+**assistant8**+arch6。
- 拒因码 `ASSISTANT_DISABLED_IN_EXAM`。账套隔离不在 policy——留待 7c 工具集注入 CurrentContext。

## 7b 落地记录（2026-06-16）
- **SPI**（com.finlab.assistant.spi，纯 Java 无 Spring）：`LlmClient`（chat + 默认退化的 chatStream）+ 中性数据 `LlmRequest`(withMessages)/`LlmMessage`(USER/ASSISTANT/TOOL)/`LlmToolSpec`/`LlmToolCall`/`LlmTurn`(finalText/callTools 便捷构造)。agentic loop 写在引擎不在适配器，故 provider 适配器极薄（ADR-008）。
- **agentic loop 引擎**（com.finlab.assistant.domain.`AssistantConversationEngine`，白盒纯 Java）：裁决拒绝→短路不调 LLM；模型↔工具来回回喂；护栏=白名单外工具拒(`ASSISTANT_TOOL_FORBIDDEN`)、轮次上限(`ASSISTANT_TOOL_LOOP_EXCEEDED`)；累计 token + grounding 留痕。配 `ToolExecutor`(函数式,实现方注入 CurrentContext)、`AssistantReply`。
- 测试 `AssistantConversationEngineTest` **5 例** + 脚本化替身 `ScriptedLlmClient`：拒绝短路不调LLM / 直接答 / 工具来回回喂(校验TOOL结果进消息+token累计+留痕) / 白名单外工具被拒 / 轮次超限。
- **assistant 单测 13 绿（policy 8 + engine 5）**，`mvn -pl finlab-assistant -am test` BUILD SUCCESS。

## 已定决策（用户 2026-06-16 拍板）
- 实现按草案 A(SPI)+B(三表)；会话标题=**首问截断**(不额外调 LLM)；消息**一行一条**(user/assistant 各一行,便于失败留痕/重发/审计)；迁移用 **V12**(避让 S5 占的 V11)。

## 7c 落地记录（2026-06-16）
- assistant pom 加依赖：`finlab-accounting-api` + `finlab-grading` + `jackson-databind`（工具入参解析；版本由 spring-boot BOM 管）。**只用他域公开接口/dto，不碰 infra**（ArchUnit 6/6 仍绿）。
- 工具正名：`VOUCHER_LIST` → **`SUBSIDIARY_LEDGER`**（无"全部凭证"读接口，凭证按科目走 `ReportingService.subsidiaryLedger`；同步改 policy）。
- `AssistantToolContext`(accountSetId/period/studentTaskId，服务端可信) + `AssistantToolCatalog`(白名单枚举→LlmToolSpec，name=枚举名) + **`AssistantToolGateway`**（plain class，构造注入 ReportingService/AccountSetService/GradingService/ObjectMapper；`boundTo(ctx,whitelist)`→ToolExecutor）。
- **两道安全落地**：①账套/期间/作答 id 一律取 ctx，模型唯一可给 accountCode（账套内非敏感）；②白名单二次防御（未知/越界工具 `ASSISTANT_TOOL_FORBIDDEN`）。**GRADING_FINDINGS 只给状态+实际期末、不泄标准答案数字**；STANDARD_ANSWER 才给期末/方向（受白名单控）。错误码：ERR_TOOL_FORBIDDEN/NO_ACCOUNT_SET/NO_TASK/BAD_ARG。
- 测试 `AssistantToolGatewayTest` **8 例**（含"findings 不含 500.00 标准值、含 400.00 实际值"的泄露防回归）。**assistant 单测 21 绿**（policy8+engine5+gateway8）；全反应堆 + ArchUnit 6/6 BUILD SUCCESS。

## 7d + 6 落地记录（2026-06-16）
- **V12__assistant.sql**：assistant_conversation + assistant_message（红线齐：tenant_id/account_set_id 隔离、audit、version 乐观锁、deleted_at 软删、idempotency_key 唯一、status OK/FAILED/DENIED 留痕、grounding_refs 取数留痕）。assistant_config（配额）留 S10c。
- infra：AssistantConversation/MessagePO + Mapper（@Mapper，bootstrap 扫 com.finlab.* 自动拾取）。
- `PromptAssembler`（纯）：准则口径 + 角色/档位差异（学生未交卷不给答案数字）。
- `MockLlmClient`（@ConditionalOnProperty provider=mock，matchIfMissing=true → **默认无需 API Key 可启动**）：确定性——有工具先调首个、回喂后给最终答；真 provider 适配器后续以 havingValue 覆盖。
- **`AssistantServiceImpl`**（@Service，**不加 @Transactional** 使失败/拒绝留痕不被回滚）：
  - **上下文服务端可信派生**：mode/status/账套/期间由 `TrainingService.listStudentTasks(当前学生)` 按 studentTaskId 派生——前端伪造 mode 无法绕过考核禁用；非本人作答→`ASSISTANT_TASK_NOT_FOUND`（堵越权）。
  - 裁决拒绝→落 DENIED 消息（防作弊留痕）；放行→engine.ask→落 OK + model/token/grounding。
  - 幂等键落 ASSISTANT 行（OK/DENIED），重试 top 命中直接返回不重复调 LLM；FAILED 不带键（可重试）。
  - 异常→落 FAILED + 抛 ASSISTANT_UNAVAILABLE（旁路）。
- bootstrap pom 加 finlab-assistant 依赖（组装进可执行 app + IT classpath）。
- **AssistantServiceIT 4/4 真 MySQL 绿**：练习可答+TRIAL_BALANCE 留痕+落库 / 幂等同条 / 考核 DENIED+留痕 / 纯概念无工具。assistant 单测仍 21、ArchUnit 6/6、全反应堆 BUILD SUCCESS。

## S10a 后端地基已基本完成（policy+engine+tools+service+DB+IT 全绿，Mock provider）
剩余 S10a：web 层(controller + SSE + SecurityConfig /api/assistant/** + ArchUnit assistant 断言) + 真 provider 适配器(Anthropic/国产)+config + OpenAPI/SDK。然后 S10b 教师助手、前端。

## 5 落地记录（2026-06-16）
- `AssistantController` POST `/api/assistant/messages`（body AskMessageRequest{conversationId?,studentTaskId?,question}；Idempotency-Key 头）→ AssistantReplyView。SSE 流式端点待补。
- **SecurityConfig 未改**：`anyRequest().authenticated()` 已覆盖 `/api/assistant/**`（认证即可，考核禁用在业务层 AssistantPolicy 裁决，不走路径 RBAC）——也避开并发 admin/S5 对 SecurityConfig 的同改。
- ArchitectureTest 加 **规则7 assistant_is_outermost**（最外围域，无人可编译依赖 assistant）。**ArchUnit 7/7**。
- `AssistantApiIT`（MockMvc+真JWT+真MySQL）2 例：认证学生问概念→200 allowed/OK/conversationId；未认证→401。
- 验证：assistant 单测 21 + ArchUnit 7 + AssistantApiIT 2 + AssistantServiceIT 4 全绿，BUILD SUCCESS。
- **待办**：SSE 流式端点；OpenApiExportIT 重生成 openapi.yaml + `pnpm --filter @finlab/api-client generate`（并发会话高频改 SDK，临前端联调前再做，避冲突）。

## S10a 后端已闭环（地基+web+边界 全绿，Mock provider）
剩余 S10a：① 真 provider 适配器（AnthropicLlmClient/国产）+ config（密钥走环境变量，havingValue 覆盖 mock）② SSE 流式 ③ 前端 ChatPanel + 学生工作区抽屉（可先连 Mock 后端联调）④ OpenAPI/SDK 重生成。然后 S10b 教师助手。

## 4（前端）落地记录（2026-06-16）
- `modules/assistant`：`api/assistant.ts`（**裸 fetch** POST /api/assistant/messages，Bearer 取 localStorage 同 key；避开并发高频改的 SDK；SSE 后续也用裸 fetch）+ `index.ts` barrel + `components/ChatPanel.vue`。
- **ChatPanel** 三态条：考核禁用(红,连请求都不发)/交卷后精讲(蓝)/练习(黄)/概念(灰)；气泡(user 蓝 right、assistant 灰 left、denied 红、failed 橙)；**取数留痕小标签**(引用：科目余额表…)；Enter 发送、幂等键 crypto.randomUUID 防重复；错误→失败气泡+toast。
- Workspace 接入：任务条加「🤖 BizClaw 助手」按钮 + `el-drawer`(rtl 430px) 装 ChatPanel；onMounted 取 studentTaskId/status 传入；submit 成功置 taskStatus=GRADED（助教即切"交卷后精讲"态）。
- **vue-tsc --noEmit + vite build 绿**（Workspace-*.js/css 产出）。
- 注意：浏览器实跑需后端重打 jar(V12+assistant)重启 8888——并发会话在用共享实例，**未代为重启**（同 TASK-015 口径）。

## S10a 已基本完成（后端全绿 + 前端编译绿，Mock provider）
剩余 S10a：① 真 provider 适配器 AnthropicLlmClient(+国产)+config ② SSE 流式 ③ OpenAPI/SDK 重生成 ④ E2E(需后端重启+真/Mock 实跑)。然后 S10b 教师助手。

## B（真 provider 适配器）落地记录（2026-06-16）
- 经 claude-api 技能核准 Anthropic Messages API（POST /v1/messages；headers x-api-key + anthropic-version:2023-06-01；tool_use/tool_result 严格配对；resp content/stop_reason/usage；模型 id claude-sonnet-4-6 等）。
- **协议增强**：`LlmMessage` 加 toolCalls(ASSISTANT)/toolCallId(TOOL) + 工厂 user/assistant/assistantToolCalls/toolResult；引擎改为保留"助手 tool_use 回合 + 配对 tool_result"（之前扁平化丢配对，严格协议会 400）。引擎/服务/测试调用点改用工厂。
- **`AnthropicLlmClient`**（infra，`@ConditionalOnProperty provider=anthropic`）：RestClient 调 /v1/messages；buildBody/parseTurn 抽为**静态纯方法**（不打网络可单测）；连续 TOOL 合并为一条 user 多 tool_result；密钥/baseUrl/version 走 `finlab.assistant.anthropic.*`（@Value，密钥环境变量）；模型取 LlmRequest.model。chatStream 暂用默认非流式（SSE 端点=里程碑 C）。异常→BusinessException ASSISTANT_LLM_ERROR（上层旁路落 FAILED）。
- **双 bean 互斥验证**：provider 未设→仅 Mock（matchIfMissing）；=anthropic→仅 Anthropic。IT 用缺省 Mock 启动正常。
- 测试 `AnthropicLlmClientTest` **4 例**（构建体含模型/system/工具 + tool_use↔tool_result 配对 + 文本/工具响应解析）。**assistant 单测 25**（policy8+engine5+gateway8+anthropic4）；AssistantApiIT 2 + AssistantServiceIT 4 真 MySQL 绿；ArchUnit 7/7；BUILD SUCCESS。
- **未验证项**：未对 Anthropic 真实 API 发过请求（无 key/网络），适配器按文档实现待真 key 联调；国产适配器（DashScope/DeepSeek 等）同范式后补（OpenAI 兼容端点可另写一个 @ConditionalOnProperty bean）。

## 切换到真模型（运维）
设环境/yaml：`finlab.assistant.provider=anthropic`、`finlab.assistant.model=claude-sonnet-4-6`、`finlab.assistant.anthropic.api-key=$KEY`（base-url 默认 api.anthropic.com）。未设则 provider=mock 缺省（无需 key 可跑）。**未代改 application.yml**（共享/并发，避冲突）。

## E（S10b 教师助手）落地记录（2026-06-16）
- 教师侧走**上下文注入**（直调 LlmClient，无 tool-calling——教师可见全部数据无作弊约束），AI 产出**只读不写判分**。
- 后端：`TeacherAssistantService`(+Impl @Service，**requireTeacher 业务层裁决**仅教师，不动 SecurityConfig)：
  - `draftStandardAnswer(desc,industry)`→`StandardAnswerDraft{lines[],note}`（提示模型出 JSON 数组，best-effort 解析；Mock 不出结构化→lines 空+note 原文，真模型才填）。
  - `analyzeClass(taskId)`→注入 teaching.taskStats 文本→学情分析。
  - `suggestComment(studentTaskId)`→注入 grading.getResult→评语（未判分抛 RESULT_NOT_FOUND）。
  - 异常→ASSISTANT_UNAVAILABLE（旁路）。assistant pom 加 finlab-teaching 依赖。
- web：`TeacherAssistantController` /api/assistant/teacher/{standard-draft, tasks/{id}/analysis, student-tasks/{id}/comment}（认证即可，教师裁决在服务层）。
- 前端：assistant api 加 draftStandardAnswer/analyzeClass/suggestComment（裸 fetch）；**TeacherStats 接「🤖 AI 学情分析」**按钮→蓝框展示（带"AI 参考·不计入成绩"标签）。
- 测试：`TeacherAssistantIT` **3/3 真 MySQL**（草稿非空对象/学情分析返文本/非教师 ASSISTANT_TEACHER_ONLY）；assistant 单测 25；ArchUnit 7/7；**vue-tsc+vite build 绿**；BUILD SUCCESS。
- **（G 已补，2026-06-16）** TeacherGrading 接线完成：标准答案维护卡头「🤖 AI 生成草稿」(ElMessageBox.prompt 收业务描述 + 任务行业→draftStandardAnswer→填入可编辑 lines，教师校对后既有 save→setStandard 才生效；mock 无结构化时 alert 原文)；改分抽屉「🤖 AI 评语」→suggestComment 填入意见框。vite build 绿。**S10b 前端 100% 接通**（学情分析+草稿+评语）。

## S10 MVP 两端已基本完成
学生端(S10a 全)：policy/engine/tools/service/DB/web/ChatPanel/Anthropic 适配器。教师端(S10b)：草稿/学情分析/评语后端+IT 全绿，学情分析前端已接。

## S10c 加固落地记录（2026-06-16，TASK-024）
- **V14__assistant_config.sql**：租户级 enabled + daily_message_quota（一租户一行，无行回退默认 enabled=true/quota=50）。仅落两个**可强制执行**维度；**并发限流诚实缓到 Redis**，不放空字段冒充已实现。
- `AssistantConfigService(+Impl)`：get/update(管理员 upsert)/enabled/dailyMessageQuota。
- **`AssistantServiceImpl.ask` 前置裁决**（幂等命中后、组工具前）：总开关关→`ASSISTANT_DISABLED_BY_ADMIN`；当日「已应答」(ASSISTANT/OK)计数≥额度→`ASSISTANT_QUOTA_EXCEEDED`，**直接抛不污染会话历史**（区别防作弊 DENIED）；额度按已应答计精准封顶模型成本。构造多注入 configService。
- **`AssistantAuditService(+Impl)`**（管理员只读，CurrentContext 租户隔离）：listConversations(批量聚合 token，2 查询避 N+1)/messages(明细含失败/拒绝/取数留痕)/tenantUsage(OK-only SQL 聚合)。`AssistantMessageMapper` 加 3 个 @Select(countAnsweredSince/aggregateByConversation/tenantUsage)。
- `AssistantAdminController` 挂 **`/api/admin/assistant/**`——复用 ADR-010 既有 `/api/admin/** ROLE_ADMIN`，不改 SecurityConfig**。
- 前端 `AdminAssistant.vue`（裸 fetch：配额开关表单 + 用量卡 + 会话审计表 + 消息抽屉）+ 路由 `/admin/assistant` + 菜单「🤖 智能助教」；assistant api 加 5 个 admin 函数。
- **测试**：`AssistantHardeningIT` **5/5 真 MySQL**；assistant 单测 25、ArchUnit 7/7、既有 IT(Api2/Service4/Teacher3) 无回归；BUILD SUCCESS。前端 vue-tsc **我方文件 0 错**（全量 6 错均为并发 S6 改 grading/api-client 未 regen 所致）。决策 ADR-011。
- **并发坑**：基线绿后被并发 **S6 成本核算**给 GradingService 加 `getStandard(Long,Long)`，破我模块 test fake——只补本模块 `AssistantToolGatewayTest.FakeGrading` 一个 override，未碰他们 GradingService。**未重打/重启共享 8888**。

## C/F 增强落地记录（2026-06-17，TASK-027，决策 ADR-015）
- **C SSE 流式打字机**：引擎加 `ask(...,Consumer<String> onDelta)` 重载（仅最终答回合走 chatStream，3 参委托 4 参）；`AssistantServiceImpl.ask/askStream` 共用 `askInternal(onDelta)`（裁决/工具/落库/幂等/配额一致）；`MockLlmClient.chatStream` 按 8 字切片多帧；`AssistantController` 加 `POST /api/assistant/messages/stream`(SseEmitter)——前端 **fetch+ReadableStream POST 带 Bearer**（非 EventSource，解决 SSE 鉴权开放点）、**请求线程捕获 CurrentContext→工作线程 set/clear**（ThreadLocal 透传）；事件 delta/done/error。前端 `assistant.ts` askStream + `ChatPanel` 逐字气泡。
- **F 国产 provider**：`OpenAiCompatLlmClient`（provider=openai，OpenAI 兼容覆盖 DashScope/DeepSeek/Kimi，内网改 base-url），buildBody/parseTurn 静态纯方法离线单测，function-calling tool_calls↔role=tool。
- **测试**：assistant 单测 **31**（+openai4/+mock1/+engine 流式1）；bootstrap 全 IT 绿（Api2/Hardening5/Service4/Teacher3 真库、ArchUnit7/7、BUILD SUCCESS）；前端 `pnpm build` ✓ 绿。
- **未跑**：SSE 浏览器/E2E 未实跑（运行中 8888 早于 V14/SSE，未单方重启）；真 provider 未对真实 API 发请求（无 key）。

## S10d 模型自助配置落地记录（2026-06-17，TASK-031，决策 ADR-016）
- 用户要"前端添加模型、密钥加密保存"。**密钥红线放宽为密文入库**：`AesGcmCipher`(AES-256-GCM，主密钥走环境变量 `finlab.assistant.crypto-key`)；DB 存密文，视图只给掩码+keyConfigured、永不回显明文，编辑留空=保持原密钥。
- **V18__assistant_model.sql**(每租户多行、is_active 至多一个、软删+乐观锁)；`AssistantModelService` CRUD/activate + `resolveActive(tenantId)`(无行回退默认 mock)。
- **运行时路由**：去掉适配器 @ConditionalOnProperty → `LlmClientFactory` 按 ResolvedModel 现建；`AssistantServiceImpl`/`TeacherAssistantServiceImpl` 每请求解析 client+模型 id。端点 `/api/admin/assistant/models`。前端 AdminAssistant.vue 加「模型配置」卡+加/改弹窗。
- **测试**：assistant 单测 36（+AesGcmCipher5）；AssistantModelIT 5/5 真库（加密不回显/解密路由/单 active/留空保持/租户隔离）；全 IT 绿 ArchUnit 7/7 BUILD SUCCESS；前端 build 绿。
- D 实跑现在更顺：管理端加一条 openai/anthropic 模型+填真 key+启用即生效，**无需改配置文件/重启**（仍需协调重启含 V14/V18 的 8888 jar 一次）。

## 隔离实跑 + E2E（2026-06-17，TASK-031 续）
- 用户选"另起端口"：隔离栈 **后端 8889 + 独立库 finlab_s10d**（spring-boot:run 从 classes 跑、不锁共享 finlab.jar，Flyway 全新至 V19 含 V18）+ **前端 5175**（throwaway `vite.s10d.config.ts` 代理 8889，不动共享 5173/vite.config）。
- curl 实测全绿：模型 CRUD(密文入库/仅掩码无明文) · 激活 openai 假 key→ask 命中真适配器报 ASSISTANT_LLM_ERROR(证运行时路由) · 删除回退 mock · **SSE 7 帧 delta+done**。
- **Playwright E2E 绿**：`e2e/assistant-model.spec.ts`（throwaway `playwright.s10d.config.ts`→5175）管理员加模型→掩码可见(不含明文)→启用→删除，1 passed，截图 `e2e/screenshots/s10d-model-config.png`。
- 隔离栈留着供用户点查/真模型试跑；清理由用户后续处理。

## 下一步（剩余 S10，均有外部前置）
- **D 真模型实跑**：配 `finlab.assistant.provider=anthropic|openai` + `*.api-key=$KEY` + `model=` → 协调重启含 V14+assistant+SSE 的统一 8888 jar → 浏览器走通四条端到端 + 上游真 token 级 SSE（可在适配器覆盖 chatStream 接真流）。
- **Playwright E2E**：同上需统一重启后端（学生 BizClaw 抽屉问答看流式气泡 + 管理端配额/审计页）。
- **并发限流**：待 Redis 分布式计数。
- 按任务维度额度：小增强，待需要。
> 历史下一步（均已完成）：grill-me→7a policy→7b SPI/engine→7c tools→7d+6 service/DB→5 web/边界。——policy 裁决 → AssistantToolCatalog 建 tools → AssistantToolGateway.boundTo(从会话+CurrentContext 绑 ctx) → AssistantConversationEngine.ask → 落库会话/消息(一行一条)+幂等(Idempotency-Key)+失败记录(status=FAILED 旁路) + **V12__assistant.sql** 三表。再 5(契约/SecurityConfig 含 SSE 鉴权/ArchUnit assistant 断言) + provider 适配器(Anthropic/国产)+config + 前端。
> 并发提醒：S5(出纳) 已落 BankReconciliationTest 等到共享树；改 bootstrap/ArchitectureTest/CLAUDE/记忆/decisions-log 前先 Read。迁移已约定用 V12。
