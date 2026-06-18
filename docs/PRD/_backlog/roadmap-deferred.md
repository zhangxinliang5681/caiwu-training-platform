# 留白功能排期（Backlog · 优先级）

> **排期方式**：优先级 backlog（不绑定具体日期），逐条走 `CLAUDE.md §4` 的 12 步切片流程。
> **立项**：2026-06-18（承 TASK-058 收尾；用户拍板「优先级 backlog」+「已有国产 LLM key」）。
> **排序依据**：S6h/S7g 无外部依赖、纯价值先行；国产 key 已具备 → S10-D 解锁；S5b 依赖 S10-D 真 LLM 才有诊断价值。

---

## 优先级总览

| 序 | 切片 | 名称 | 白盒点 | 外部依赖 | 预估 | 状态 |
|----|------|------|--------|----------|------|------|
| **P1** | S6h | 成本结转两法：平行结转法 + 定额比例法 | 核算引擎 | 无 | ~2–3d | ⬜ |
| **P2** | S7g | VAT 销项/进项账上取数（扩 COA 子科目） | 计税 | 无（DB 迁移 V33） | ~3–4d | ⬜ |
| **P3** | S10-D | 真 LLM（国产）key 联调 + SSE 真流 + E2E | —（旁路） | 国产 key（✅ 已具备） | ~1–2d | ⬜ |
| **P4** | S5b | 出纳银行对账 AI 诊断（消费 S10 助教） | —（AI 不计分） | 依赖 S10-D | ~2–3d | ⬜ |

预估为单人 dev-day 粗估，含前后端 + 测试 + E2E。

---

## 明细

### P1 · S6h 成本结转两法（平行结转法 / 定额比例法）
- **范围**：在现有 S6 成本核算引擎上补两种结转/分配法——①**平行结转分步法**（各步骤不计上一步半成品、份额并行结转入完工）；②**定额比例法**（按定额工时/定额费用比例在完工与在产间分配）。
- **白盒点**：核算引擎（确定性逐环节判分，**AI 不计分**——承 ADR-012/009 红线）。
- **前置**：S6 成本基建已就绪（CostAccounting 引擎 / CostAccountingGrading / 凭证结转）。无外部依赖。
- **关键产出**：domain 两法纯 Java（同引擎双用算标答+判分）+ 单测；CostAccountingService/Controller 扩 method 入参；前端 CostWorkspace 选法；Flyway（如需新列）；Playwright `*-closure` E2E。
- **边界**：不含其他冷门成本法；沿用现有 COA。

### P2 · S7g VAT 销项/进项账上取数（双轨第二轨）
- **范围**：增值税从「手工录入」扩到「账上取数」——从 2221「应交税费」**销项/进项明细子科目**自动归集销项税额/进项税额，预填申报表（只读不改账，承 S7f CIT 账上取数 / S8a-2 范式）。
- **白盒点**：计税（FromBooks 归集纯 Java 可审）。
- **前置/关键改动**：**扩 COA 子科目**——2221 下设「销项税额/进项税额/已交税金」等明细（Flyway **V33**，账上取数才有挂靠点；这是本切片主要工作量与风险）。`VatDataFromBooks` 按 COA 编码从 trialBalance 归集；TaxService `prefillVatFromBooks(setId,period)`；前端「账上取数建题」按钮。
- **边界**：留抵/多档税率口径沿用现引擎；优惠/预缴仍超纲（见下）。

### P3 · S10-D 真 LLM（国产）key 联调 + SSE 真流 + E2E
- **范围**：兑现 ADR-008/015/016 预留的「真 provider 实跑」——用**已具备的国产 key**走 `OpenAiCompatLlmClient`（DashScope/DeepSeek/Kimi 之一），管理端「模型配置」录 base-url/model/key（**AES-GCM 密文入库**，承 ADR-016），真 API 烟测 + SSE 浏览器实跑/E2E。
- **依赖**：国产 key（✅）。无新架构。
- **关键产出**：选定厂商兼容端点联调；`chatStream` 真 token 级流（替换 Mock 切片）冒烟；assistant E2E（学生 ask + 流式打字机）；token 用量/额度真实校验。
- **边界**：受控知识库/向量 RAG 仍二期；Anthropic 真 key 可后补（同适配器已就绪）。

### P4 · S5b 出纳银行对账 AI 诊断（消费 S10 助教）
- **范围**：给银行对账/余额调节表配 AI 诊断——指出未达账项分类是否合理、调节方向错在哪（**纯诊断、不改分**，对账判分仍由确定性 `ReconciliationGrading`，承 ADR-009 红线）。
- **依赖**：**S10-D**（真 LLM 才有诊断价值；Mock 无意义）。
- **关键产出**：`AssistantPolicy` 加对账诊断工具白名单（本人账套只读）；ToolGateway 暴露对账结论只读工具；前端 CashierWorkspace 诊断面板；幂等/失败留痕（旁路非阻塞）。
- **边界**：诊断不写 score / 不改 recon_submission。

---

## 收尾杂项（非切片，随手清）
- **E2E 可移植性**：`grading-closure` / `standard-echo` 两 spec 硬编码 `localhost:8888` → 改为走 `baseURL` 相对请求，便于隔离实例一次跑全 18 spec（TASK-058 仅这两个未在隔离栈跑）。
- **CashierWorkspace 3 处 TS6133**（route/assigned/reconResult 未用变量）：归 S11 前端 WIP 会话清理，勿越界改他人在制代码。

---

## 不做的事（明确超纲，非本 backlog）
- VAT 税收优惠 / 预缴 / 留抵退税进阶口径；CIT 预缴与汇算清缴。
- 服务业综合案例 COA、capstone 案例 Update。
- AI 受控知识库 / 向量 RAG（二期）。
