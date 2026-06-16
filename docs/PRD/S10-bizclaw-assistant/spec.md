# S10 · BizClaw 智能助教 — spec

切片：S10-bizclaw-assistant ｜ 阶段三（教学增强）｜ 立项：2026-06-16（grill-me 已过，用户直接决策签字）
定位：用户 BizClaw 品牌（前身见 `_reference` MES demo 的 `financeAnswer`）升级为**读真实账目、分角色管控、Tool-calling 自取数据**的智能助教。
决策/签字人：用户直接拍板（本切片不出 HTML demo，grill-me 后直接进 Vue）。

## 一句话目标
给学生和教师各配一个 AI 助手：学生在**练习模式 / 考核交卷后**获得答疑与错题精讲；教师获得标准答案草稿 / 学情分析 / 评语建议。AI 通过系统**只读接口工具**自取数据后分析回复，**全程旁路、绝不阻塞记账/判分主流程**。

---

## 二、核心口径（grill-me 锁定，逐条不可违）

### 1. 防作弊边界（白盒，最高优先）
- **考核（EXAM）模式：助手全禁**。点开只显示"考核中助手不可用"。
- 助手仅在 **PRACTICE 练习模式** 与 **EXAM 交卷后（studentTaskStatus ∈ SUBMITTED/GRADED）** 可用。
- **标准答案工具的解锁时机**：练习全程**绝不**读 `grading_standard_line`；学生**点"提交判分"之后**，错题精讲阶段才解锁标准答案工具（学生侧）。
- **hintLevel 提示档位**由**教师发布任务时逐题设**（保守 / 标准 / 详细），影响练习模式 AI 的提示尺度。
- 管控点 = **工具白名单**（AI 能调哪些工具），按 `角色 × 模式 × 作答状态` 决定，纯 Java `AssistantPolicy` 强制，**服务端裁决，绝不信前端**。

### 2. 越权 / 账套隔离
- 学生侧 AI 可调的所有工具**强制注入 `CurrentContext.tenantId + userId + accountSetId`**，只能解读当前登录学生自己的当前账套。问"隔壁同学账套"取不到数。

### 3. 教师助手的危险操作
- **AI 生成的标准答案 = 草稿，永不直接生效**。只填入教师标准答案编辑表单当建议值，**教师逐行确认、手动保存才走 `setStandard`**。
- 草稿推理来源 = **教师写的业务描述 / 原始单据文字 → 推每科期末余额 + 理由**（不模拟做账）。
- **学情分析 / 评语 = 纯参考**，只展示给教师，**绝不写回 `score` / `grading_result` / 任何判分数据**。

### 4. 健壮性 / 成本（旁路原则）
- LLM 超时 / 限流 / 挂 → **落一条失败记录** + 前端提示"助手暂时不可用"。**核心系统记账/判分绝不因 AI 受影响**。
- **额度 / 并发 / 限速由管理员后台配置**；学校统一付费；尽量不限速，保障多班级同时上课可用；计数预留 Redis，按需启用。
- 发消息带 **`Idempotency-Key`** 去重，防双击/重试触发多次 LLM 调用烧 token。

### 5. 知识来源
- MVP 概念答疑用**模型自身知识 + prompt 约束**（以中国现行会计准则为准，拿不准明确让学生问老师）。受控知识库（教材/准则向量检索）= 二期。

### 6. 留存 / 隐私
- 会话**后台持久留存**（审计 / 过程评价）。
- **学生可看不可删**自己的会话历史；**教师 / 管理员可查任意学生会话**（防作弊审计）。软删除字段保留作后台管理。
- prompt 严禁带口令 / 密钥 / 其他学生 PII。

---

## 三、范围（做）

### 后端 — 新增域模块 `finlab-assistant`（jar）
- 依赖：`accounting-api`（读报表/凭证/科目）+ `training` + `grading` + `teaching` + `common`；最外围，无人依赖它（无环，守 ArchUnit）。
- `domain/`（纯 Java，无 Spring/DB，可单测）：
  - `AssistantPolicy` — 输入 `角色×模式×作答状态×hintLevel` → 输出**可用工具白名单 + 出口约束**（白盒防作弊，单测覆盖：考核拒答 / 练习不给答案 / 交卷后解锁）。
  - `PromptAssembler` — 组装「系统人格 + 准则约束 + 工具结果 + 用户问题」。
  - `AssistantTools` — 工具定义（语义层），映射到他域只读服务。
- `spi/ LlmClient` — 厂商无关接口（`chat` / `chatStream`），便于 Mock 单测 + 双轨切换。
- `infra/` — `AnthropicLlmClient` + 一个国产适配器（如 DashScope/DeepSeek），`@ConditionalOnProperty(finlab.assistant.provider)` 注入。
- `web/ AssistantController` — `/api/assistant/**`，含 **SSE 流式**端点。
- **工具集（只读，全部强制带 CurrentContext）**：试算平衡/科目余额表、最近凭证/明细账、科目表（F7 同源）、判分 findings 结论；**标准答案工具仅在「教师」或「学生且已交卷」时进白名单**。

### 数据模型（守审计/软删/乐观锁红线，Flyway `V11__assistant.sql` 集中在 bootstrap）
- `assistant_conversation`(id, tenant_id, account_set_id?, student_task_id?, user_id, role, mode_at_ask, created/updated_at/by, deleted_at, version)
- `assistant_message`(id, conversation_id, sender[USER/ASSISTANT], content, model, token_count, grounding_refs(JSON 记录调了哪些工具), created_at/by, version)
- `assistant_config`(tenant_id, daily_token_quota, per_task_quota, concurrency_limit, ... 管理员可配) — 或并入现有配置表，待 step5 定。

### 通用语言新增词（先进 `docs/ubiquitous-language.md` 再写代码）
`assistant`(智能助教) / `conversation`(会话) / `message` / `hintLevel`(提示档位 CONSERVATIVE/STANDARD/DETAILED) / `assistantScope`(可见边界) / `assistantTool`(只读工具) / `groundingRefs`(取数留痕)。

### 前端
- `modules/assistant/`（api/store/`ChatPanel.vue`，SSE 流式渲染 + 打字效果 + "引用了哪些系统数据"的小标注）。
- **学生端**：工作区右侧**可收起聊天抽屉**；状态条体现"练习可用 / 考核禁用 / 交卷后精讲"；考核模式点开显示禁用提示。
- **教师端**：`TeacherGrading`（AI 生成标准答案草稿 → 填表单 / AI 评语建议）、`TeacherStats`（AI 学情分析）嵌入 AI 面板按钮。
- `hintLevel` 选择器接入教师发布任务表单（training）。
- **管理端**：`assistant_config` 配置页（额度/并发/provider 只读展示）。

### 模型选型
- 双轨可切换（用户定）：`finlab.assistant.provider=anthropic|<国产>`，密钥走环境变量（红线）。
- 任务分层建议：答疑/错题讲解 → Sonnet 4.6；便宜分类/policy 判定 → Haiku 4.5；教师学情分析重推理 → Opus 4.8。国产侧按同档对应。

---

## 四、不做（明确边界，留待后续）
- **考核进行中**的任何 AI 辅助（全禁，不做"概念也能问"的折中）。
- **受控知识库 / 向量 RAG**（教材/准则语料检索）→ 二期。
- AI **模拟做账**推标准答案（只基于业务描述推建议值）。
- AI **直接写任何判分/账务数据**（标准答案草稿、学情、评语全不落判分库）。
- 学生**删除**会话；**多模态**（上传图片/语音识别原始单据）→ later。
- 复杂限速/排队中间件（MVP 计数 + 旁路降级即可，Redis 按需）。

---

## 五、模块影响清单
| 模块 | 影响 |
|---|---|
| `finlab-assistant`（**新增**） | 全新域模块 + 父 POM 注册 + bootstrap 组装 |
| `finlab-bootstrap` | `V11__assistant.sql`；`SecurityConfig` 加 `/api/assistant/**` 规则（学生/教师按角色，考核禁用在业务层裁决）；新增 ArchUnit 断言（assistant 只引他域 *-api / 公开接口）；assistant 配置项 |
| `finlab-common` | 可能补 `CurrentContext` 已够用；SSE/失败记录无横切新增 |
| `accounting-api` / `training` / `grading` / `teaching` | **只读复用现有公开接口**，原则上不改；若缺只读查询（如按 studentTaskId 取 findings 已有）按需补 -api 只读方法 |
| `docs/ubiquitous-language.md` | 新增 assistant 段 |
| `docs/openapi.yaml` + `packages/api-client` | 新增 assistant 路径后重跑 OpenApiExportIT + regen SDK |
| `apps/web` | 新增 `modules/assistant`；改 student workspace / teacher grading+stats / admin / training 发布表单(hintLevel) |

## 六、前端交互焦点清单（替代 HTML demo，用户跳过 demo 直接 Vue）
- 学生抽屉三态：练习可用（绿）/ 考核禁用（灰+提示）/ 交卷后精讲（蓝）。
- SSE 流式打字 + 中断降级提示。
- 错题精讲：AI 引用 findings + 标准答案，逐科目讲"为什么扣分、应该怎么改"。
- 教师标准答案草稿：AI 填建议值进可编辑表单 + 每行理由，教师改后手动保存才生效（明显的"草稿/未生效"标记）。
- "引用了哪些系统数据"小标注（取数留痕可视化，体现 grounding 可信）。

## 七、验收（全部真模型真接口真数据，用户要求演示也用真实数据）
**必须真跑通的四条端到端**：
1. 学生练习模式问概念 → AI 流式回答（带准则约束口径）。
2. 学生提交判分后 → AI 调工具读 findings + 标准答案 → 错题精讲。
3. 考核模式点开助手 → 显示禁用。
4. 教师生成标准答案草稿 → 填入表单 → 教师改后保存生效（走 setStandard）。

**质量门**：
- `AssistantPolicy` 纯 Java 单测全绿（考核拒答 / 练习不泄答案 / 交卷解锁 / 越权取不到他人账套）。
- `LlmClient` Mock 化的服务单测（不真打 LLM 也能验编排/policy）。
- Testcontainers IT：会话落库 + 失败记录 + 幂等去重。
- ArchUnit 4+ 规则仍绿（assistant 边界）。
- Playwright E2E 覆盖上面四条（真后端 8888 + 真前端 5173 + 真 MySQL + 真模型）。
- `verify.sh` exit 0。

## 八、内部里程碑（切片偏大，分三段）
- **S10a** 地基 + 学生答疑：`finlab-assistant` 模块 + `LlmClient` 双轨 SPI + `AssistantPolicy` + 工具集 + `V11` + 学生工作区 ChatPanel + 练习答疑 + 交卷后错题精讲 + 考核禁用。
- **S10b** 教师助手：标准答案草稿 / 学情分析 / 评语建议。
- **S10c** 加固：管理员额度/并发配置 + 失败留痕 + 会话审计查看 + token 计数 + E2E。
