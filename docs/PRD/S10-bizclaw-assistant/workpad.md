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

## 下一步（用户选）
- B 真 provider 适配器 AnthropicLlmClient + config（密钥走环境变量，havingValue 覆盖 mock；翻译层不打网络单测）——让"演示用真实数据"成立
- C SSE 流式端点 + ChatPanel 打字机渲染
- D 重打后端 jar + 重启 8888 + 前端联调实跑（需协调并发会话，会占用共享实例）
- E S10b 教师助手（标准答案草稿/学情分析/评语）
建议 B：补上真模型，MVP 才算"真数据"闭环；SSE/E2E 随后。
> 历史下一步（均已完成）：grill-me→7a policy→7b SPI/engine→7c tools→7d+6 service/DB→5 web/边界。——policy 裁决 → AssistantToolCatalog 建 tools → AssistantToolGateway.boundTo(从会话+CurrentContext 绑 ctx) → AssistantConversationEngine.ask → 落库会话/消息(一行一条)+幂等(Idempotency-Key)+失败记录(status=FAILED 旁路) + **V12__assistant.sql** 三表。再 5(契约/SecurityConfig 含 SSE 鉴权/ArchUnit assistant 断言) + provider 适配器(Anthropic/国产)+config + 前端。
> 并发提醒：S5(出纳) 已落 BankReconciliationTest 等到共享树；改 bootstrap/ArchitectureTest/CLAUDE/记忆/decisions-log 前先 Read。迁移已约定用 V12。
